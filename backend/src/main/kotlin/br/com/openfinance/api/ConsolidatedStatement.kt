package br.com.openfinance.api

import br.com.openfinance.AppException
import br.com.openfinance.pluggy.*
import java.math.BigDecimal
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant
import kotlinx.serialization.json.*

data class ConsolidatedQuery(val connectionIds: List<String>, val period: StatementPeriod) {
    companion object {
        fun parse(query: String?): ConsolidatedQuery {
            val parameters = try {
                query.orEmpty().split('&').map {
                    val pair = it.split('=', limit = 2)
                    URLDecoder.decode(pair[0], Charsets.UTF_8) to URLDecoder.decode(pair.getOrElse(1) { "" }, Charsets.UTF_8)
                }
            } catch (_: IllegalArgumentException) { invalidQuery() }
            if (parameters.size != 3 || parameters.map { it.first }.toSet() != setOf("connectionIds", "dateFrom", "dateTo")) invalidQuery()
            val values = parameters.toMap()
            val ids = values.getValue("connectionIds").split(',')
            if (ids.isEmpty() || ids.size > 100 || ids.distinct().size != ids.size || ids.any { !Regex("[A-Za-z0-9-]{1,64}").matches(it) }) invalidQuery()
            val period = StatementPeriod.parse("dateFrom=${URLEncoder.encode(values.getValue("dateFrom"), Charsets.UTF_8)}&dateTo=${URLEncoder.encode(values.getValue("dateTo"), Charsets.UTF_8)}")
            return ConsolidatedQuery(ids, period)
        }
        private fun invalidQuery(): Nothing = throw AppException("INVALID_QUERY", "Informe connectionIds separados por vírgula, sem repetições, dateFrom e dateTo. Não são aceitos parâmetros extras.")
    }
}

class ConsolidatedStatement(private val registry: ConnectionRegistry) {
    fun report(query: ConsolidatedQuery): JsonObject {
        // Resolve every ID before any upstream request. Unknown selections never produce partial success.
        val names = registry.list().associate { it.objectValue()["id"].stringValue() to it.objectValue()["name"].stringValue() }
        val services = query.connectionIds.map { it to registry.service(it) }
        val included = mutableListOf<JsonObject>()
        val connections = services.map { (id, service) ->
            val name = names.getValue(id)
            try {
                val accounts = service.accounts()
                // Atomic per bank: if one account fails, omit this bank entirely and mark its failure.
                val statements = accounts.map { account ->
                    val result = service.statement(account["id"].stringValue(), query.period)
                    buildJsonObject {
                        result.forEach { (key, value) -> put(key, value) }
                        put("connectionId", id); put("connectionName", name)
                    }
                }
                included.addAll(statements)
                buildJsonObject {
                    put("id", id); put("name", name); put("status", if (accounts.isEmpty()) "NO_ACCOUNTS" else "SUCCESS")
                    put("accountCount", accounts.size); put("summaryByCurrency", summaries(statements))
                }
            } catch (error: Exception) {
                buildJsonObject {
                    put("id", id); put("name", name); put("status", "FAILED")
                    put("accountCount", JsonNull); put("summaryByCurrency", JsonNull)
                    put("error", buildJsonObject {
                        put("code", if (error is AppException) error.code else "INTERNAL_ERROR")
                        put("message", "Não foi possível consultar todas as contas deste banco. Ele ficou fora dos totais; tente novamente.")
                    })
                }
            }
        }
        val failures = connections.count { it["status"].stringValue() == "FAILED" }
        fun rows(field: String): JsonArray = JsonArray(included.flatMap { statement ->
            val account = statement["account"].objectValue()
            statement[field].arrayValue().map { row -> buildJsonObject {
                row.objectValue().forEach { (key, value) -> put(key, value) }
                put("connectionId", statement.getValue("connectionId")); put("connectionName", statement.getValue("connectionName"))
                put("accountId", account.getValue("id")); put("accountName", account.getValue("name"))
            } }
        }.sortedWith(compareBy({ it["date"].stringValue() }, { it["occurredAt"].stringValue() },
            { it["connectionId"].stringValue() }, { it["accountId"].stringValue() }, { it["id"].stringValue() })))
        val days = included.flatMap { statement -> statement["dailySummary"].arrayValue().map { row ->
            JsonObject(row.objectValue() + ("currency" to statement.getValue("currency")))
        } }.groupBy { it["date"].stringValue() to it["currency"].stringValue() }
        return buildJsonObject {
            put("status", if (failures == services.size) "FAILED" else if (failures > 0) "PARTIAL" else "COMPLETE")
            put("partial", failures > 0); put("fetchedAt", Instant.now().toString())
            put("period", buildJsonObject { put("dateFrom", query.period.from.toString()); put("dateTo", query.period.to.toString()) })
            put("connections", JsonArray(connections)); put("summaryByCurrency", summaries(included))
            put("dailySummary", JsonArray(days.entries.sortedWith(compareBy({ it.key.first }, { it.key.second })).map { (key, values) ->
                buildJsonObject { put("date", key.first); put("currency", key.second); combine(values).forEach { (k, v) -> put(k, v) } }
            }))
            for (field in listOf("inflows", "outflows", "pending", "unclassified")) put(field, rows(field))
            put("warnings", JsonArray(buildSet {
                add("Movimentação bruta: transferências entre suas contas não foram eliminadas. Fluxo líquido não é saldo nem lucro.")
                add("Dados disponíveis no provedor; o resultado não garante cobertura histórica integral.")
                if (failures > 0) add("Resultado incompleto: bancos com falha foram excluídos integralmente dos totais.")
                included.forEach { s -> s["warnings"].arrayValue().forEach { add(it.stringValue()) } }
            }.map(::JsonPrimitive)))
        }
    }
}

private fun summaries(statements: List<JsonObject>): JsonArray = JsonArray(statements.groupBy { it["currency"].stringValue() }.toSortedMap().map { (currency, group) ->
    buildJsonObject { put("currency", currency); combine(group.map { it["summary"].objectValue() }).forEach { (k, v) -> put(k, v) } }
})

private fun combine(summaries: List<JsonObject>): JsonObject = buildJsonObject {
    for (field in listOf("inflowCount", "outflowCount", "transactionCount")) put(field, summaries.sumOf { it[field].integerValue() })
    for (field in listOf("inflowTotal", "outflowTotal", "netFlow")) {
        val total = if (summaries.any { it[field] == JsonNull }) null else summaries.fold(BigDecimal.ZERO) { sum, row -> sum + row[field].decimal() }
        put(field, total)
    }
}
