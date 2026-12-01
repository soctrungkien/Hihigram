package xyz.nextalone.nagram.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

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
}
