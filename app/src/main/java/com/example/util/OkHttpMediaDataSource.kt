package com.example.util

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpUtil
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException

/**
 * Media3 [HttpDataSource] backed by OkHttp with fast IPv4-first DNS, persistent Keep-Alive sockets,
 * immediate cancellation on [close], instant rejection of non-media HTML pages, and bounded
 * HTTP 200 skip protection so unseekable huge MP4s never freeze for 30+ seconds.
 */
@UnstableApi
class OkHttpMediaDataSource private constructor(
    private val callFactory: Call.Factory,
    private val userAgent: String,
    private val defaultRequestProperties: HttpDataSource.RequestProperties?
) : BaseDataSource(true), HttpDataSource {

    private val requestProperties = HttpDataSource.RequestProperties()
    private var dataSpec: DataSpec? = null

    @Volatile
    private var activeCall: Call? = null
    private var response: Response? = null
    private var responseByteStream: InputStream? = null
    private var opened = false
    private var bytesToSkip = 0L
    private var bytesToRead = 0L
    private var bytesSkipped = 0L
    private var bytesRead = 0L

    class Factory(
        private val callFactory: Call.Factory,
        private val userAgent: String = NetworkRangeChecker.USER_AGENT
    ) : HttpDataSource.BaseFactory() {
        override fun createDataSourceInternal(
            defaultRequestProperties: HttpDataSource.RequestProperties
        ): HttpDataSource = OkHttpMediaDataSource(callFactory, userAgent, defaultRequestProperties)
    }

    override fun getUri(): Uri? = response?.request?.url?.toString()?.let(Uri::parse) ?: dataSpec?.uri

    override fun getResponseCode(): Int = response?.code ?: -1

    override fun getResponseHeaders(): Map<String, List<String>> =
        response?.headers?.toMultimap() ?: emptyMap()

    override fun setRequestProperty(name: String, value: String) {
        requestProperties.set(name, value)
    }

    override fun clearRequestProperty(name: String) {
        requestProperties.remove(name)
    }

    override fun clearAllRequestProperties() {
        requestProperties.clear()
    }

    override fun open(dataSpec: DataSpec): Long {
        this.dataSpec = dataSpec
        bytesRead = 0L
        bytesSkipped = 0L
        transferInitializing(dataSpec)

        val request = buildRequest(dataSpec)
        val call = callFactory.newCall(request)
        activeCall = call

        val executedResponse: Response = try {
            call.execute()
        } catch (e: IOException) {
            activeCall = null
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                dataSpec,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }

        response = executedResponse
        val body = executedResponse.body
        responseByteStream = body?.byteStream()

        val responseCode = executedResponse.code
        if (!executedResponse.isSuccessful) {
            if (responseCode == 416) {
                val documentSize = HttpUtil.getDocumentSize(executedResponse.header("Content-Range"))
                if (dataSpec.position == documentSize) {
                    opened = true
                    transferStarted(dataSpec)
                    return if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else 0L
                }
            }
            val errorBody = runCatching { responseByteStream?.readBytes() }.getOrNull() ?: ByteArray(0)
            val headers = executedResponse.headers.toMultimap()
            closeConnectionQuietly()
            val cause = if (responseCode == 416) {
                androidx.media3.datasource.DataSourceException(
                    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                )
            } else {
                null
            }
            throw HttpDataSource.InvalidResponseCodeException(
                responseCode,
                executedResponse.message,
                cause as? IOException,
                headers,
                dataSpec,
                errorBody
            )
        }

        val contentType = executedResponse.header("Content-Type")
            .orEmpty()
            .substringBefore(';')
            .trim()
            .lowercase()
        val uriLower = dataSpec.uri.toString().lowercase()
        val isExpectedMedia = !isHtmlOrDocResponse(contentType, uriLower)
        if (!isExpectedMedia) {
            val headers = executedResponse.headers.toMultimap()
            closeConnectionQuietly()
            throw HttpDataSource.InvalidContentTypeException(contentType, dataSpec)
        }

        bytesToSkip = if (responseCode == 200 && dataSpec.position != 0L) dataSpec.position else 0L
        if (bytesToSkip > MAX_NON_RANGE_SKIP_BYTES) {
            closeConnectionQuietly()
            throw HttpDataSource.HttpDataSourceException(
                "Server returned HTTP 200 without Range support for offset $bytesToSkip",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }

        val contentLength = body?.contentLength() ?: C.LENGTH_UNSET.toLong()
        bytesToRead = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            contentLength != C.LENGTH_UNSET.toLong() -> (contentLength - bytesToSkip).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }

        opened = true
        transferStarted(dataSpec)
        return bytesToRead
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        return try {
            skipInternal()
            readInternal(buffer, offset, length)
        } catch (e: IOException) {
            val spec = dataSpec ?: DataSpec(Uri.EMPTY)
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                spec,
                HttpDataSource.HttpDataSourceException.TYPE_READ
            )
        }
    }

    override fun close() {
        runCatching { activeCall?.cancel() }
        activeCall = null
        if (opened) {
            opened = false
            transferEnded()
        }
        closeConnectionQuietly()
        dataSpec = null
    }

    private fun buildRequest(dataSpec: DataSpec): Request {
        val builder = Request.Builder().url(dataSpec.uri.toString())

        val headers = LinkedHashMap<String, String>()
        defaultRequestProperties?.snapshot?.let { headers.putAll(it) }
        headers.putAll(requestProperties.snapshot)
        headers.putAll(dataSpec.httpRequestHeaders)

        var hasUserAgent = false
        for ((k, v) in headers) {
            if (k.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            builder.header(k, v)
        }
        if (!hasUserAgent) {
            builder.header("User-Agent", userAgent)
        }
        builder.header("Accept", "*/*")

        if (!dataSpec.isFlagSet(DataSpec.FLAG_ALLOW_GZIP)) {
            builder.header("Accept-Encoding", "identity")
        }

        val rangeHeader = HttpUtil.buildRangeRequestHeader(dataSpec.position, dataSpec.length)
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader)
        }

        val httpBody = dataSpec.httpBody
        val requestBody = when {
            httpBody != null -> httpBody.toRequestBody(headers["Content-Type"]?.toMediaTypeOrNull())
            dataSpec.httpMethod == DataSpec.HTTP_METHOD_POST -> ByteArray(0).toRequestBody(null)
            else -> null
        }

        when (dataSpec.httpMethod) {
            DataSpec.HTTP_METHOD_POST -> builder.post(requestBody ?: ByteArray(0).toRequestBody(null))
            DataSpec.HTTP_METHOD_HEAD -> builder.head()
            else -> builder.get()
        }

        return builder.build()
    }

    private fun skipInternal() {
        if (bytesSkipped == bytesToSkip) return
        val stream = responseByteStream ?: throw IOException("Stream closed while skipping")
        val skipBuf = ByteArray(16 * 1024)
        while (bytesSkipped < bytesToSkip) {
            if (Thread.currentThread().isInterrupted) {
                throw InterruptedIOException()
            }
            val remaining = bytesToSkip - bytesSkipped
            val toRead = minOf(remaining, skipBuf.size.toLong()).toInt()
            val read = stream.read(skipBuf, 0, toRead)
            if (read == -1) {
                throw IOException("Unexpected EOF while skipping to start position")
            }
            bytesSkipped += read
            bytesTransferred(read)
        }
    }

    private fun readInternal(buffer: ByteArray, offset: Int, readLength: Int): Int {
        if (readLength == 0) return 0
        var maxRead = readLength
        if (bytesToRead != C.LENGTH_UNSET.toLong()) {
            val bytesRemaining = bytesToRead - bytesRead
            if (bytesRemaining <= 0L) return C.RESULT_END_OF_INPUT
            maxRead = minOf(maxRead.toLong(), bytesRemaining).toInt()
        }
        val stream = responseByteStream ?: return C.RESULT_END_OF_INPUT
        val read = stream.read(buffer, offset, maxRead)
        if (read == -1) {
            return C.RESULT_END_OF_INPUT
        }
        bytesRead += read
        bytesTransferred(read)
        return read
    }

    private fun closeConnectionQuietly() {
        runCatching { activeCall?.cancel() }
        activeCall = null
        runCatching { responseByteStream?.close() }
        runCatching { response?.close() }
        responseByteStream = null
        response = null
    }

    companion object {
        private const val MAX_NON_RANGE_SKIP_BYTES = 8L * 1024L * 1024L

        internal fun isHtmlOrDocResponse(contentType: String, uriLower: String): Boolean {
            if (uriLower.contains(".m3u8") || uriLower.contains(".mpd")) return false
            return contentType.startsWith("text/html") ||
                contentType.contains("application/xhtml")
        }
    }
}
