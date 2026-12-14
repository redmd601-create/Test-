package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class NetworkStatus(
    val isOnline: Boolean = true,
    val isWifi: Boolean = true,
    val isSlowConnection: Boolean = false
)

class NetworkMonitor(context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var reachabilityConfirmed: Boolean = true

    private val _status = MutableStateFlow(readCurrentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            reachabilityConfirmed = true
            _status.value = readCurrentStatus()
        }

        override fun onLost(network: Network) {
            reachabilityConfirmed = false
            _status.value = readCurrentStatus()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val hasNet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (hasNet && networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                reachabilityConfirmed = true
            }
            _status.value = readCurrentStatus()
        }
    }

    init {
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
        }
    }

    fun refresh() {
        val osOnline = readOsHasInternet()
        if (osOnline && !reachabilityConfirmed) {
            reachabilityConfirmed = true
        }
        _status.value = readCurrentStatus()
    }

    fun reportReachabilityResult(isReachable: Boolean) {
        reachabilityConfirmed = isReachable
        _status.value = readCurrentStatus()
    }

    /**
     * Lightweight HEAD/Range probe against the stream host or Firebase to verify real reachability
     * when OS network state claims connected or when playback/refresh stalls.
     */
    suspend fun probeReachability(targetUrl: String): Boolean = withContext(Dispatchers.IO) {
        if (!readOsHasInternet()) {
            reportReachabilityResult(false)
            return@withContext false
        }
        val probeUrl = targetUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        } ?: DEFAULT_REACHABILITY_URL

        val reachable = runCatching {
            val headReq = Request.Builder()
                .url(probeUrl)
                .head()
                .header("User-Agent", NetworkRangeChecker.USER_AGENT)
                .build()
            probeClient.newCall(headReq).execute().use { resp ->
                if (resp.code in 200..499) true else false
            }
        }.getOrElse {
            runCatching {
                val rangeReq = Request.Builder()
                    .url(probeUrl)
                    .get()
                    .header("Range", "bytes=0-0")
                    .header("User-Agent", NetworkRangeChecker.USER_AGENT)
                    .build()
                probeClient.newCall(rangeReq).execute().use { resp ->
                    resp.code in 200..499
                }
            }.getOrDefault(false)
        }
        reportReachabilityResult(reachable)
        reachable
    }

    private fun readOsHasInternet(): Boolean {
        val active = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun readCurrentStatus(): NetworkStatus {
        val active = connectivityManager.activeNetwork
            ?: return NetworkStatus(isOnline = false, isWifi = false, isSlowConnection = true)
        val caps = connectivityManager.getNetworkCapabilities(active)
            ?: return NetworkStatus(isOnline = false, isWifi = false, isSlowConnection = true)
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isSlow = !isWifi && caps.linkDownstreamBandwidthKbps in 1..1800
        return NetworkStatus(
            isOnline = hasInternet && reachabilityConfirmed,
            isWifi = isWifi,
            isSlowConnection = isSlow
        )
    }

    fun unregister() {
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
    }

    companion object {
        private const val DEFAULT_REACHABILITY_URL = "https://anime-galaxy-network-default-rtdb.firebaseio.com/.json?shallow=true"
    }
}
