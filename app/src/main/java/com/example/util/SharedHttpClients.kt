package com.example.util

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Resolves IPv4 addresses ahead of IPv6 so dual-stack mobile carriers and routers
 * never stall for 10–20 seconds on unreachable IPv6 routes before falling back to IPv4.
 */
object Ipv4FirstDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = Dns.SYSTEM.lookup(hostname)
        if (addresses.size <= 1) return addresses
        val ipv4 = ArrayList<InetAddress>(addresses.size)
        val ipv6 = ArrayList<InetAddress>(addresses.size)
        for (addr in addresses) {
            if (addr is Inet4Address) {
                ipv4.add(addr)
            } else {
                ipv6.add(addr)
            }
        }
        return if (ipv4.isEmpty()) addresses else ipv4 + ipv6
    }
}

/**
 * Shared OkHttp client pools with IPv4-first DNS and dedicated dispatchers:
 * - [videoClient] and [downloadClient] disable disk cache (.cache(null)) so streamed video
 *   never accumulates in app cache folders, while supporting HTTP/2 + HTTP/1.1 negotiation
 *   and slow-network-safe timeouts.
 * - [imageClient] adds standard Browser User-Agent + Accept headers so CDNs never reject posters with 403.
 * - [probeClient] runs on an isolated dispatcher so link checks never block video streams.
 */
object SharedHttpClients {
    private val mediaConnectionPool = ConnectionPool(16, 4, TimeUnit.MINUTES)
    private val imageConnectionPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

    private val videoDispatcher = Dispatcher().apply {
        maxRequests = 24
        maxRequestsPerHost = 6
    }
    private val imageDispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 12
    }
    private val probeDispatcher = Dispatcher().apply {
        maxRequests = 8
        maxRequestsPerHost = 2
    }

    private val browserImageHeaderInterceptor = Interceptor { chain ->
        val orig = chain.request()
        val builder = orig.newBuilder()
        if (orig.header("User-Agent") == null) {
            builder.header("User-Agent", NetworkRangeChecker.USER_AGENT)
        }
        if (orig.header("Accept") == null) {
            builder.header("Accept", "image/avif,image/webp,image/png,image/jpeg,image/*,*/*;q=0.8")
        }
        chain.proceed(builder.build())
    }

    val videoClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(videoDispatcher)
            .connectionPool(mediaConnectionPool)
            .dns(Ipv4FirstDns)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .cache(null)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    val downloadClient: OkHttpClient by lazy {
        videoClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .cache(null)
            .build()
    }

    val imageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .connectionPool(imageConnectionPool)
            .dns(Ipv4FirstDns)
            .addInterceptor(browserImageHeaderInterceptor)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(probeDispatcher)
            .connectionPool(ConnectionPool(8, 2, TimeUnit.MINUTES))
            .dns(Ipv4FirstDns)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .cache(null)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(false)
            .build()
    }
}
