package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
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
        .connectTimeout(5000, TimeUnit.MILLISECONDS)
        .readTimeout(5000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var observedSlowConnection: Boolean = false

    private val _status = MutableStateFlow(readCurrentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            observedSlowConnection = false
            _status.value = readCurrentStatus()
        }

        override fun onLost(network: Network) {
            _status.value = readCurrentStatus(lostNetwork = network)
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _status.value = readCurrentStatus()
        }
    }

    init {
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
        }
    }

    fun refresh() {
        observedSlowConnection = false
        _status.value = readCurrentStatus()
    }

    fun reportReachabilityResult(isReachable: Boolean) {
        // Keep online when OS reports active internet so slow connections never falsely lock online episodes.
        observedSlowConnection = !isReachable
        _status.value = readCurrentStatus()
    }

    /**
     * Checks stream host latency without ever flagging active slow mobile/Wi-Fi networks as "offline".
     * Only a missing OS internet capability marks isOnline = false.
     */
    suspend fun probeReachability(targetUrl: String): Boolean = withContext(Dispatchers.IO) {
        val osHasInternet = readOsHasInternet()
        if (!osHasInternet) {
            _status.value = NetworkStatus(isOnline = false, isWifi = false, isSlowConnection = true)
            return@withContext false
        }
        val probeUrl = targetUrl.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        } ?: DEFAULT_REACHABILITY_URL

        val startedMs = SystemClock.elapsedRealtime()
        val reachable = runCatching {
            val headReq = Request.Builder()
                .url(probeUrl)
                .head()
                .header("User-Agent", NetworkRangeChecker.USER_AGENT)
                .build()
            probeClient.newCall(headReq).execute().use { resp ->
                resp.code in 200..499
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
        val elapsedMs = SystemClock.elapsedRealtime() - startedMs
        observedSlowConnection = !reachable || elapsedMs >= 1800L
        _status.value = readCurrentStatus()
        osHasInternet
    }

    private fun readOsHasInternet(): Boolean {
        val active = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun readCurrentStatus(lostNetwork: Network? = null): NetworkStatus {
        val active = connectivityManager.activeNetwork
        if (active == null || active == lostNetwork) {
            return NetworkStatus(isOnline = false, isWifi = false, isSlowConnection = true)
        }
        val caps = connectivityManager.getNetworkCapabilities(active)
            ?: return NetworkStatus(isOnline = false, isWifi = false, isSlowConnection = true)
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return computeNetworkStatus(
            hasInternetCapability = hasInternet,
            isWifi = isWifi,
            downstreamBandwidthKbps = caps.linkDownstreamBandwidthKbps,
            observedSlow = observedSlowConnection
        )
    }

    fun unregister() {
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
    }

    companion object {
        private const val DEFAULT_REACHABILITY_URL = "https://anime-galaxy-network-default-rtdb.firebaseio.com/.json?shallow=true"

        fun computeNetworkStatus(
            hasInternetCapability: Boolean,
            isWifi: Boolean,
            downstreamBandwidthKbps: Int,
            observedSlow: Boolean = false
        ): NetworkStatus {
            val isSlow = !hasInternetCapability ||
                (!isWifi && downstreamBandwidthKbps in 1..2500) ||
                observedSlow
            return NetworkStatus(
                isOnline = hasInternetCapability,
                isWifi = isWifi,
                isSlowConnection = isSlow
            )
        }
    }
}
