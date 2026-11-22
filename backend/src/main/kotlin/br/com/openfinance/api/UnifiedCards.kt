package br.com.openfinance.api

import br.com.openfinance.AppException
import java.net.URLDecoder
import java.time.Instant
import kotlinx.serialization.json.*

class UnifiedCards(private val registry: ConnectionRegistry) {
    fun report(query: String?): JsonObject {
        val pairs = try {
            query.orEmpty().split('&').map { part -> part.split('=', limit = 2).map { URLDecoder.decode(it, Charsets.UTF_8) } }
        } catch (_: IllegalArgumentException) { invalid() }
        if (pairs.size != 1 || pairs[0].size != 2 || pairs[0][0] != "connectionIds") invalid()
        val ids = pairs[0][1].split(',')
        if (ids.size > 100 || ids.distinct().size != ids.size || ids.any { !Regex("[A-Za-z0-9-]{1,64}").matches(it) }) invalid()
        val services = ids.map { it to registry.service(it) }
        val names = registry.list().associate { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("name") }
        val cards = mutableListOf<JsonObject>()
        val connections = services.map { (id, service) ->
            try {
                val found = service.cards()
                cards.addAll(found.map { JsonObject(it + mapOf("connectionId" to JsonPrimitive(id), "connectionName" to names.getValue(id))) })
                buildJsonObject {
                    put("id", id); put("name", names.getValue(id))
                    put("status", if (found.isEmpty()) "NO_CARDS" else "SUCCESS"); put("cardCount", found.size)
                }
            } catch (error: Exception) {
                buildJsonObject {
                    put("id", id); put("name", names.getValue(id)); put("status", "FAILED"); put("cardCount", JsonNull)
                    put("error", buildJsonObject {
                        put("code", if (error is AppException) error.code else "INTERNAL_ERROR")
                        put("message", "Não foi possível consultar os cartões deste banco. Tente novamente.")
                    })
                }
            }
        }
        val failed = connections.count { it.getValue("status").jsonPrimitive.content == "FAILED" }
        return buildJsonObject {
            put("status", if (failed == services.size) "FAILED" else if (failed > 0) "PARTIAL" else "COMPLETE")
            put("partial", failed > 0); put("fetchedAt", Instant.now().toString())
            put("connections", JsonArray(connections)); put("cards", JsonArray(cards))
            put("warnings", buildJsonArray { if (failed > 0) add("Resultado incompleto: os cartões dos bancos com falha não estão na lista.") })
        }
    }

    private fun invalid(): Nothing = throw AppException("INVALID_QUERY", "Informe somente connectionIds separados por vírgula, sem repetições.")
}
