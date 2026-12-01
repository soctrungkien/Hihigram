package xyz.nextalone.nagram.network

object NetworkLogManager {

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        params: Map<String, String> = emptyMap()
    ): NetworkLoggingInterceptor.HttpResult =
        NetworkLoggingInterceptor.execute("GET", url, headers, params, null)

    suspend fun post(
        url: String,
        body: String = "",
        headers: Map<String, String> = emptyMap(),
        params: Map<String, String> = emptyMap()
    ): NetworkLoggingInterceptor.HttpResult =
        NetworkLoggingInterceptor.execute("POST", url, headers, params, body)

    suspend fun put(
        url: String,
        body: String = "",
        headers: Map<String, String> = emptyMap(),
        params: Map<String, String> = emptyMap()
    ): NetworkLoggingInterceptor.HttpResult =
        NetworkLoggingInterceptor.execute("PUT", url, headers, params, body)

    suspend fun delete(
        url: String,
        headers: Map<String, String> = emptyMap(),
        params: Map<String, String> = emptyMap()
    ): NetworkLoggingInterceptor.HttpResult =
        NetworkLoggingInterceptor.execute("DELETE", url, headers, params, null)
}
