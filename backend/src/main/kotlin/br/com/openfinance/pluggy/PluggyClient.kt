package br.com.openfinance.pluggy

import br.com.openfinance.AppException
import br.com.openfinance.Config
import br.com.openfinance.invalidResponse
import java.net.URI
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class PluggyClient(
    private val config: Config,
    private val transport: HttpTransport = JdkHttpTransport(),
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    private val now: () -> Instant = Instant::now,
) {
    private var apiKey: String? = null

    @Synchronized
    fun get(path: String): JsonElement {
        if (!Regex("/(?:items/[A-Za-z0-9-]+|accounts\\?[^#]+|bills\\?[^#]+|v2/transactions\\?[^#]+)").matches(path)) invalidResponse()
        if (apiKey == null) authenticate()
        return try {
            request(path, auth = false)
        } catch (error: AppException) {
            if (error.code != "HTTP_401") throw error
            authenticate()
            request(path, auth = false)
        }
    }

    private fun authenticate() {
        apiKey = request("/auth", auth = true).objectValue()["apiKey"].stringValue()
    }

    private fun request(path: String, auth: Boolean): JsonElement {
        repeat(3) { attempt ->
            val response = try {
                transport.send(ApiRequest(
                    uri = URI.create("https://api.pluggy.ai$path"),
                    method = if (auth) "POST" else "GET",
                    headers = if (auth) mapOf("Content-Type" to "application/json") else mapOf("X-API-KEY" to checkNotNull(apiKey)),
                    body = if (auth) buildJsonObject {
                        put("clientId", config.clientId)
                        put("clientSecret", config.clientSecret)
                    }.toString() else null,
                ))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw AppException("NETWORK_ERROR", "Consulta interrompida. Tente novamente.")
            } catch (_: Exception) {
                throw AppException("NETWORK_ERROR", "Falha de rede ou timeout ao acessar a Pluggy. Tente novamente.")
            }
            if ((response.status == 429 || response.status >= 500) && attempt < 2) {
                val retryMs = retryDelay(response.header("Retry-After"))
                if (retryMs > 10_000) throw AppException("RETRY_LATER", "Limite temporário da Pluggy. Aguarde antes de executar novamente.")
                try {
                    sleep(maxOf(250L shl attempt, retryMs))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw AppException("NETWORK_ERROR", "Consulta interrompida. Tente novamente.")
                }
                return@repeat
            }
            if (response.status !in 200..299) {
                throw AppException("HTTP_${response.status}", "A Pluggy retornou HTTP ${response.status}. Verifique credenciais, acesso e estado do sandbox no Dashboard.")
            }
            return try {
                Json.parseToJsonElement(response.body)
            } catch (_: Exception) {
                invalidResponse()
            }
        }
        throw AppException("RETRY_EXHAUSTED", "A Pluggy não respondeu após três tentativas.")
    }

    private fun retryDelay(header: String?): Long {
        if (header == null) return 0
        header.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { return (it * 1000).toLong() }
        return try {
            ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now().toEpochMilli()
        } catch (_: Exception) {
            0
        }
    }
}
