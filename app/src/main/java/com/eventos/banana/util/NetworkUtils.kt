package com.eventos.banana.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.eventos.banana.core.logging.AppLogger
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

object NetworkUtils {

    /** Verifica si el hardware de red está conectado */
    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        return when {
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }

    /**
     * Verifica conectividad real (DNS + Ping).
     * Refactorizado: ya NO usa GlobalScope (memory leak).
     * Ahora es una suspend function que se ejecuta en IO dispatcher.
     */
    suspend fun checkRealConnectivity(context: Context): Boolean {
        if (!isNetworkAvailable(context)) return false

        return withContext(Dispatchers.IO) {
            try {
                val timeoutMs = 1500
                val socket = Socket()
                val socketAddress = InetSocketAddress("8.8.8.8", 53)
                socket.connect(socketAddress, timeoutMs)
                socket.close()

                val dnsCheck = InetAddress.getByName("google.com")
                if (dnsCheck.address.isNotEmpty()) {
                    AppLogger.d("Conectividad real confirmada")
                    true
                } else {
                    AppLogger.e("DNS vacío")
                    false
                }
            } catch (e: IOException) {
                AppLogger.e(e, "Ping/DNS falló")
                false
            }
        }
    }
}
