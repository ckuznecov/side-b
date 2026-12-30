@file:OptIn(UnstableApi::class)

package app.sideb.player.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import app.sideb.player.data.SideBNetwork
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class OkHttpMediaDataSource(
    private val client: OkHttpClient,
    private val userAgent: String
) : BaseDataSource(/* isNetwork = */ true) {

    private var currentUri: Uri? = null
    private var response: Response? = null
    private var responseInputStream: InputStream? = null
    private var responseHeadersMap: Map<String, List<String>> = emptyMap()
    private var opened = false
    private var bytesToRead = 0L
    private var bytesRead = 0L

    override fun open(dataSpec: DataSpec): Long {
        currentUri = dataSpec.uri
        bytesRead = 0L
        bytesToRead = 0L
        transferInitializing(dataSpec)

        val request = buildRequest(dataSpec)
        val executedResponse = executeWithDohFallback(request)
        val code = executedResponse.code

        if (code == 416 && dataSpec.position > 0L) {
            executedResponse.close()
            opened = true
            bytesToRead = 0L
            transferStarted(dataSpec)
            return 0L
        }

        if (code !in 200..299) {
            executedResponse.close()
            throw IOException("HTTP $code")
        }

        val body = executedResponse.body
        if (body == null) {
            executedResponse.close()
            throw IOException("Empty response body")
        }

        response = executedResponse
        responseHeadersMap = executedResponse.headers.toMultimap()
        val inputStream = body.byteStream()
        responseInputStream = inputStream

        val bytesToSkip = if (code == 200 && dataSpec.position > 0L) dataSpec.position else 0L
        if (bytesToSkip > 0L) {
            try {
                skipFully(inputStream, bytesToSkip)
            } catch (e: IOException) {
                closeQuietly()
                throw e
            }
        }

        val contentLength = body.contentLength()
        bytesToRead = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            contentLength >= 0L -> (contentLength - bytesToSkip).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }

        opened = true
        transferStarted(dataSpec)
        return bytesToRead
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesToRead != C.LENGTH_UNSET.toLong()) {
            val remaining = bytesToRead - bytesRead
            if (remaining <= 0L) {
                return C.RESULT_END_OF_INPUT
            }
        }

        val maxToRead = if (bytesToRead == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesToRead - bytesRead).toInt()
        }

        val stream = responseInputStream ?: return C.RESULT_END_OF_INPUT
        val readCount = stream.read(buffer, offset, maxToRead)
        if (readCount == -1) {
            return C.RESULT_END_OF_INPUT
        }

        bytesRead += readCount
        bytesTransferred(readCount)
        return readCount
    }

    override fun getUri(): Uri? = currentUri

    override fun getResponseHeaders(): Map<String, List<String>> = responseHeadersMap

    override fun close() {
        currentUri = null
        closeQuietly()
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    private fun buildRequest(dataSpec: DataSpec): Request {
        val urlStr = dataSpec.uri.toString()
        val hostLower = dataSpec.uri.host.orEmpty().lowercase()
        val referer = when {
            hostLower.contains("zvyki.com") -> "https://zvyki.com/"
            hostLower.contains("hitmos.") -> "https://rus.hitmos.fm/"
            else -> null
        }
        val builder = Request.Builder()
            .url(urlStr)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
        if (referer != null) {
            builder.header("Referer", referer)
        }

        dataSpec.httpRequestHeaders.forEach { (key, value) ->
            builder.header(key, value)
        }

        if (dataSpec.position > 0L || dataSpec.length != C.LENGTH_UNSET.toLong()) {
            val start = dataSpec.position.coerceAtLeast(0L)
            val rangeValue = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                "bytes=$start-${start + dataSpec.length - 1L}"
            } else {
                "bytes=$start-"
            }
            builder.header("Range", rangeValue)
        }

        return builder.build()
    }

    private fun executeWithDohFallback(request: Request): Response {
        return try {
            client.newCall(request).execute()
        } catch (firstError: IOException) {
            val shouldTryDoh = firstError is SocketTimeoutException ||
                firstError is UnknownHostException ||
                firstError is java.net.ConnectException
            if (shouldTryDoh && SideBNetwork.tryRefreshDohForHost(request.url.host)) {
                client.newCall(request).execute()
            } else {
                throw firstError
            }
        }
    }

    private fun skipFully(stream: InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val skipBuffer = ByteArray(4096)
        while (remaining > 0L) {
            val chunk = minOf(remaining, skipBuffer.size.toLong()).toInt()
            val skipped = stream.read(skipBuffer, 0, chunk)
            if (skipped == -1) {
                throw EOFException("Unexpected EOF while skipping stream")
            }
            remaining -= skipped
        }
    }

    private fun closeQuietly() {
        runCatching { responseInputStream?.close() }
        responseInputStream = null
        runCatching { response?.close() }
        response = null
        responseHeadersMap = emptyMap()
        bytesToRead = 0L
        bytesRead = 0L
    }

    class Factory(
        private val client: OkHttpClient,
        private val userAgent: String
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return OkHttpMediaDataSource(client, userAgent)
        }
    }
}
