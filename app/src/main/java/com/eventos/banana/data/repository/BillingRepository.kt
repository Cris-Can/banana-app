package com.eventos.banana.data.repository

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.eventos.banana.core.logging.AppLogger

import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import com.eventos.banana.core.utils.safeCall
import com.google.firebase.functions.FirebaseFunctions

/**
 * Subscription state management
 */
enum class SubscriptionState {
    ACTIVE,         // Currently valid subscription
    EXPIRED,        // Subscription has expired
    CANCELED,       // User canceled, valid until expiryTimeMillis
    PENDING,        // Payment pending
    ON_HOLD,        // Account hold (billing issue)
    PAUSED,         // Paused subscription
    UNKNOWN         // Unable to determine state
}

@Singleton
class BillingRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userRepository: UserRepository,
    private val authRepository: com.eventos.banana.data.repository.AuthRepository,
    private val eventRepository: com.eventos.banana.data.repository.EventRepository,
    @com.eventos.banana.di.ApplicationScope private val appScope: CoroutineScope,
    private val firebaseFunctions: FirebaseFunctions
) : PurchasesUpdatedListener {

    private val _billingSetupComplete = MutableStateFlow(false)
    val billingSetupComplete: StateFlow<Boolean> = _billingSetupComplete

    private val _productDetails = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val productDetails: StateFlow<Map<String, ProductDetails>> = _productDetails
    
    private val _subscriptionState = MutableStateFlow<SubscriptionState>(SubscriptionState.UNKNOWN)
    val subscriptionState: StateFlow<SubscriptionState> = _subscriptionState
    
    private val _subscriptionExpiryMillis = MutableStateFlow<Long?>(null)
    val subscriptionExpiryMillis: StateFlow<Long?> = _subscriptionExpiryMillis
    
    // Store event ID for boost purchase using SharedPreferences to survive process death
    private val prefs = context.getSharedPreferences("billing_prefs", Context.MODE_PRIVATE)

    private var retryCount = 0

    private var pendingBoostEventId: String?
        get() = prefs.getString("pending_boost_event_id", null)
        set(value) {
            prefs.edit().putString("pending_boost_event_id", value).apply()
        }

    private val billingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    // 💰 PRODUCT IDs (Must match Google Play Console)
    companion object {
        const val SUB_BANANA_GOLD = "banana_plus_subscription"
        const val INAPP_EVENT_BOOST = "event_boost_24h"
        const val INAPP_CREDITS_3PACK = "rating_credits_3pack"
        
        // Periodic verification interval (5 minutes)
        private const val PERIODIC_VERIFICATION_INTERVAL_MS = 5 * 60 * 1000L
        private const val MAX_RETRY_COUNT = 10
    }

    init {
        startConnection()
        schedulePeriodicVerification()
    }

    fun startConnection() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    retryCount = 0
                    _billingSetupComplete.value = true
                    queryProductDetails()
                    checkActiveSubscriptions()
                    // Check for pending purchases that might have finished while app was dead
                    billingClient.queryPurchasesAsync(
                        QueryPurchasesParams.newBuilder()
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build()
                    ) { result, purchases ->
                        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                            purchases.forEach { handlePurchase(it) }
                        }
                    }
                } else {
                    retryCount++
                    AppLogger.e("BillingRepository", "Setup failed (retry $retryCount/$MAX_RETRY_COUNT): ${billingResult.debugMessage}")
                    if (retryCount < MAX_RETRY_COUNT) {
                        appScope.launch {
                            kotlinx.coroutines.delay(5000)
                            if (!_billingSetupComplete.value) {
                                startConnection()
                            }
                        }
                    } else {
                        AppLogger.e("BillingRepository", "Max retries reached for billing setup, giving up")
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingSetupComplete.value = false
                AppLogger.d("BillingRepository", "Billing service disconnected, will retry")
            }
        })
    }
    
    /**
     * Schedule periodic subscription verification
     * Runs every hour to check subscription status
     */
    private fun schedulePeriodicVerification() {
        appScope.launch {
            while (true) {
                kotlinx.coroutines.delay(PERIODIC_VERIFICATION_INTERVAL_MS)
                if (_billingSetupComplete.value) {
                    verifySubscriptionStatus()
                }
            }
        }
    }
    
    /**
     * Verify subscription status by querying Google Play
     */
    private fun verifySubscriptionStatus() {
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        ) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                val goldPurchase = purchases.find { it.products.contains(SUB_BANANA_GOLD) }
                
                if (goldPurchase != null) {
                    val state = determineSubscriptionState(goldPurchase)
                    _subscriptionState.value = state
                    _subscriptionExpiryMillis.value = goldPurchase.originalJson?.let {
                        try { org.json.JSONObject(it).optLong("expiryTimeMillis", 0) } catch (e: org.json.JSONException) { 0 }
                    }
                    
                    AppLogger.d("BillingRepository", "Subscription verification: state=$state")
                } else {
                    // No subscription found locally — force server-side verification
                    _subscriptionState.value = SubscriptionState.UNKNOWN
                    _subscriptionExpiryMillis.value = null
                    serverSideForceVerify()
                }
            }
        }
    }
    
    /**
     * Call Cloud Function to force-verify subscription status server-side
     */
    private fun serverSideForceVerify() {
        val uid = authRepository.currentUid() ?: return
        appScope.launch {
            val functions = firebaseFunctions
            functions
                .getHttpsCallable("validateAndGrantPurchase")
                .call(hashMapOf("forceVerify" to true))
                .addOnSuccessListener {
                    AppLogger.d("BillingRepository", "Server-side force verify completed")
                }
                .addOnFailureListener { e ->
                    AppLogger.w(e, "BillingRepository", "Server-side force verify failed")
                }
        }
    }
    
    /**
     * Determine subscription state from purchase data
     */
    private fun determineSubscriptionState(purchase: Purchase): SubscriptionState {
        return when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                // Check if auto-renewing is enabled
                val purchaseData = purchase.originalJson
                if (purchaseData != null) {
                    return try {
                        val json = org.json.JSONObject(purchaseData)
                        val autoRenewing = json.optBoolean("autoRenewing", true)
                        val expiryTimeMillis = json.optLong("expiryTimeMillis", 0)

                        if (System.currentTimeMillis() > expiryTimeMillis) {
                            SubscriptionState.EXPIRED
                        } else if (autoRenewing) {
                            SubscriptionState.ACTIVE
                        } else {
                            SubscriptionState.CANCELED
                        }
                    } catch (e: org.json.JSONException) {
                        AppLogger.e(e, "Failed to parse purchase data")
                        SubscriptionState.UNKNOWN // fail-closed: no asumir ACTIVE
                    }
                }
                SubscriptionState.UNKNOWN // fail-closed: no asumir ACTIVE si no hay purchaseData
            }
            Purchase.PurchaseState.PENDING -> SubscriptionState.PENDING
            else -> SubscriptionState.UNKNOWN
        }
    }

    private fun queryProductDetails() {
        val subParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(SUB_BANANA_GOLD)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            ).build()

        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(INAPP_EVENT_BOOST)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(INAPP_CREDITS_3PACK)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()

        billingClient.queryProductDetailsAsync(subParams) { billingResult, result ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                updateProductMap(result.productDetailsList)
            }
        }
        
        billingClient.queryProductDetailsAsync(inAppParams) { billingResult, result ->
             if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                updateProductMap(result.productDetailsList)
            }
        }
    }

    private fun updateProductMap(newList: List<ProductDetails>) {
        val current = _productDetails.value.toMutableMap()
        newList.forEach { current[it.productId] = it }
        _productDetails.value = current
    }

    fun launchBillingFlow(activity: Activity, productId: String, eventId: String? = null): Boolean {
        val productDetails = _productDetails.value[productId]
        if (productDetails == null) {
            AppLogger.e("Product not found: $productId. Check Google Play Console.")
            return false
        }
        
        // Store Pending Event ID Persistently
        if (eventId != null) {
            pendingBoostEventId = eventId
        }

        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: ""
        
        val productDetailsParamsList = listOf(
            BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .apply {
                if (offerToken.isNotEmpty()) setOfferToken(offerToken)
            }
            .build()
        )

        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(productDetailsParamsList)
            .build()

        billingClient.launchBillingFlow(activity, billingFlowParams)
        return true
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                handlePurchase(purchase)
            }
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            // User canceled
        } else {
            // Handle other errors
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged) {
                val acknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                
                billingClient.acknowledgePurchase(acknowledgePurchaseParams) { billingResult ->
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        // Grant entitlement
                         appScope.launch {
                            grantEntitlement(purchase)
                        }
                    }
                }
            } else {
                 appScope.launch {
                    grantEntitlement(purchase)
                }
            }
        }
    }
    
    // 🔥 Grant Logic — Delegated to Server-Side Cloud Function (C2 Audit Fix)
    private suspend fun grantEntitlement(purchase: Purchase) {
        val uid = authRepository.currentUid() ?: return
        
        purchase.products.forEach { productId ->
            val result = safeCall("BillingRepository", "grantEntitlement[$productId]") {
                val data = hashMapOf(
                    "purchaseToken" to purchase.purchaseToken,
                    "productId" to productId,
                    "packageName" to context.packageName,
                    "eventId" to (if (productId == INAPP_EVENT_BOOST) pendingBoostEventId else null)
                )
                
                val functions = firebaseFunctions
                functions
                    .getHttpsCallable("validateAndGrantPurchase")
                    .call(data)
                    .await()
                
                AppLogger.d("Purchase validated server-side for $productId")
                if (productId == INAPP_EVENT_BOOST) {
                    pendingBoostEventId = null
                    consumePurchase(purchase.purchaseToken)
                } else if (productId == INAPP_CREDITS_3PACK) {
                    consumePurchase(purchase.purchaseToken)
                }
            }

            if (productId == SUB_BANANA_GOLD && result.isSuccess) {
                _subscriptionState.value = SubscriptionState.ACTIVE
                verifySubscriptionStatus()
            }
        }
    }

    private fun consumePurchase(purchaseToken: String, retryCount: Int = 3) {
        val consumeParams = ConsumeParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        billingClient.consumeAsync(consumeParams) { billingResult, _ ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK && retryCount > 0) {
                AppLogger.w("BillingRepository", "consumeAsync failed (retries left: $retryCount), retrying...")
                appScope.launch {
                    kotlinx.coroutines.delay((4 - retryCount) * 2000L) // backoff: 2s, 4s, 6s
                    consumePurchase(purchaseToken, retryCount - 1)
                }
            }
        }
    }
    
    fun checkActiveSubscriptions() {
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        ) { billingResult, purchases -> 
             if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                 val goldPurchase = purchases.find { it.products.contains(SUB_BANANA_GOLD) }
                 
                 if (goldPurchase != null) {
                     val state = determineSubscriptionState(goldPurchase)
                     _subscriptionState.value = state
                     
                     AppLogger.d("BillingRepository", "Subscription state refreshed: $state")
                 } else {
                     // No active subscription — trigger server-side verify
                     _subscriptionState.value = SubscriptionState.UNKNOWN
                     serverSideForceVerify()
                 }
             }
        }
    }
    
    /**
     * Get current subscription status for UI display
     */
    fun getSubscriptionInfo(): SubscriptionInfo {
        return SubscriptionInfo(
            state = _subscriptionState.value,
            expiryMillis = _subscriptionExpiryMillis.value,
            productId = if (_subscriptionState.value == SubscriptionState.ACTIVE) SUB_BANANA_GOLD else null
        )
    }
    
    /**
     * Check if user currently has active premium
     */
    suspend fun hasActivePremium(): Boolean {
        val uid = authRepository.currentUid() ?: return false
        val profile = userRepository.getUserProfile(uid)
        
        // Check local profile first
        if (profile?.isGold == true) {
            return true
        }
        
        // Check subscription state
        return _subscriptionState.value == SubscriptionState.ACTIVE || _subscriptionState.value == SubscriptionState.CANCELED
    }
    
    /**
     * Data class for subscription info
     */
    data class SubscriptionInfo(
        val state: SubscriptionState,
        val expiryMillis: Long?,
        val productId: String?
    ) {
        val isPremium: Boolean
            get() = state == SubscriptionState.ACTIVE || state == SubscriptionState.CANCELED
            
        val timeUntilExpiry: Long?
            get() = expiryMillis?.let { it - System.currentTimeMillis() }
    }
}
