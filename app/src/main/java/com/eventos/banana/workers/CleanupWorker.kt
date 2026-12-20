package com.eventos.banana.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.auth.FirebaseAuth
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import androidx.hilt.work.HiltWorker
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import com.eventos.banana.core.logging.AppLogger
import java.util.Date

@HiltWorker
class CleanupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFunctions: FirebaseFunctions
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val BATCH_PAGE_SIZE = 450L
        private const val DEFAULT_RETENTION_DAYS = 3
    }

    override suspend fun doWork(): Result {
        val currentUser = firebaseAuth.currentUser ?: return Result.success()
        val uid = currentUser.uid

        // Fusionar conversaciones duplicadas en el servidor (conserva mensajes,
        // elige como keeper la conversación más reciente y elimina duplicados).
        try {
            val result = firebaseFunctions.getHttpsCallable("mergeDuplicateConversations")
                .call()
                .await()
            AppLogger.d("CleanupWorker", "mergeDuplicateConversations: ${result.data}")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "Error merging duplicate conversations")
        }

        val userDoc = firestore.collection("users").document(uid).get().await()
        val retentionDays = (userDoc.getLong("notificationRetentionDays")?.toInt()) ?: DEFAULT_RETENTION_DAYS
        val cutoffMillis = System.currentTimeMillis() - retentionDays * 24L * 60 * 60 * 1000
        val cutoff = Timestamp(Date(cutoffMillis))

        cleanupNotifications(uid, cutoff)
        cleanupProfileViews(uid, cutoff)

        return Result.success()
    }

    private suspend fun cleanupNotifications(uid: String, cutoff: Timestamp) {
        val snapshot = firestore.collection("notifications")
            .whereEqualTo("userId", uid)
            .whereLessThan("createdAt", cutoff)
            .get()
            .await()

        val toDelete = snapshot.documents

        toDelete.chunked(500).forEach { batch ->
            val writeBatch = firestore.batch()
            batch.forEach { writeBatch.delete(it.reference) }
            writeBatch.commit().await()
        }
    }

    private suspend fun cleanupProfileViews(uid: String, cutoff: Timestamp) {
        val snapshot = firestore.collection("users").document(uid)
            .collection("profile_views")
            .whereLessThan("timestamp", cutoff)
            .get()
            .await()

        val toDelete = snapshot.documents

        toDelete.chunked(500).forEach { batch ->
            val writeBatch = firestore.batch()
            batch.forEach { writeBatch.delete(it.reference) }
            writeBatch.commit().await()
        }
    }
}
