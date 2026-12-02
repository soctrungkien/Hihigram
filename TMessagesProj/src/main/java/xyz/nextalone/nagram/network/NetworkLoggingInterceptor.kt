package xyz.nextalone.nagram.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NetworkLoggingInterceptor {

    data class HttpResult(
        val statusCode: Int,
        val responseHeaders: String,
        val responseBody: String,
        val errorMessage: String? = null
    )

    suspend fun execute(
        method: String,
        urlString: String,
        headers: Map<String, String> = emptyMap(),
        params: Map<String, String> = emptyMap(),
        body: String? = null
    ): HttpResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var statusCode = 0
        val respHeaders = StringBuilder()
        var respBody = ""
        var errorMsg: String? = null
        try {
            val url = URL(urlString)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 30_000
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null && (method == "POST" || method == "PUT" || method == "PATCH")) {
                    doOutput = true
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { it.write(body) }
                }
            }
            statusCode = conn.responseCode
            conn.headerFields?.forEach { (k, v) ->
                if (k != null) {
                    respHeaders.append(k).append(": ").append(v.joinToString(", ")).append("\n")
                }
            }
            val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            if (stream != null) {
                respBody = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            }
            conn.disconnect()
        } catch (e: Exception) {
            errorMsg = e.message ?: e.javaClass.simpleName
        } finally {
            val elapsed = System.currentTimeMillis() - start
            val reqHeaders = headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }
            val reqParams = params.entries.joinToString("&") { "${it.key}=${it.value}" }
            NetworkLogDb.save(
                NetworkLogItem(
                    start,
                    method,
                    urlString,
                    statusCode,
                    elapsed,
                    reqHeaders,
                    body ?: "",
                    reqParams,
                    respHeaders.toString(),
                    respBody,
                    errorMsg
                )
            )
        }
        HttpResult(statusCode, respHeaders.toString(), respBody, errorMsg)
    }

    @JvmStatic
    fun formatTimestamp(timestamp: Long): String {
        return try {
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
        } catch (e: Exception) {
            timestamp.toString()
        }
    }

    @JvmStatic
    fun formatResponseTime(responseTime: Long): String {
        return if (responseTime >= 1000) java.lang.String.format(Locale.US, "%.2f s", responseTime / 1000f) else "$responseTime ms"
    }

    @JvmStatic
    fun getMethodColor(method: String): Int {
        return when (method.uppercase(Locale.ROOT)) {
            "POST", "PUT", "PATCH" -> 0xFF4CAF50.toInt()
            "DELETE" -> 0xFFF44336.toInt()
            "HEAD", "OPTIONS" -> 0xFF9C27B0.toInt()
            else -> 0xFF2196F3.toInt()
        }
    }

    @JvmStatic
    fun getStatusCodeColor(statusCode: Int): Int {
        return when {
            statusCode in 200..299 -> 0xFF4CAF50.toInt()
            statusCode in 300..399 -> 0xFF2196F3.toInt()
            statusCode in 400..499 -> 0xFFFF9800.toInt()
            statusCode >= 500 -> 0xFFF44336.toInt()
            else -> 0xFF9E9E9E.toInt()
        }
    }
}
