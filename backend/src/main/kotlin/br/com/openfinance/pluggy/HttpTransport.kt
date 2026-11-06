package br.com.openfinance.pluggy

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class ApiRequest(val uri: URI, val method: String, val headers: Map<String, String>, val body: String? = null) {
    override fun toString(): String = "ApiRequest([REDACTED])"
}

class ApiResponse(val status: Int, val body: String, val headers: Map<String, String> = emptyMap()) {
    fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    override fun toString(): String = "ApiResponse(status=$status)"
}

fun interface HttpTransport {
    fun send(request: ApiRequest): ApiResponse
}

class JdkHttpTransport : HttpTransport {
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(20))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()

    override fun send(request: ApiRequest): ApiResponse {
        val builder = HttpRequest.newBuilder(request.uri).timeout(Duration.ofSeconds(20))
        request.headers.forEach { (name, value) -> builder.header(name, value) }
        val publisher = request.body?.let { HttpRequest.BodyPublishers.ofString(it, Charsets.UTF_8) }
            ?: HttpRequest.BodyPublishers.noBody()
        val response = client.send(builder.method(request.method, publisher).build(), HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
        return ApiResponse(response.statusCode(), response.body(), response.headers().map().mapValues { it.value.first() })
    }
}
