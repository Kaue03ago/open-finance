package br.com.openfinance.api

import br.com.openfinance.AppException
import br.com.openfinance.invalidResponse
import br.com.openfinance.pluggy.*
import java.math.BigDecimal
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlinx.serialization.json.*

data class StatementPeriod(val from: LocalDate, val to: LocalDate) {
    init { if (from > to) invalidPeriod() }
    companion object {
        fun parse(query: String?): StatementPeriod {
            try {
                val pairs = query.orEmpty().split('&').map {
                    val parts = it.split('=', limit = 2)
                    URLDecoder.decode(parts[0], Charsets.UTF_8) to URLDecoder.decode(parts.getOrElse(1) { "" }, Charsets.UTF_8)
                }
                if (pairs.size != 2 || pairs.map { it.first }.toSet() != setOf("dateFrom", "dateTo")) invalidPeriod()
                val params = pairs.toMap()
                fun parseDate(key: String): LocalDate {
                    val value = params.getValue(key)
                    if (!Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(value)) invalidPeriod()
                    return LocalDate.parse(value)
                }
                return StatementPeriod(parseDate("dateFrom"), parseDate("dateTo"))
            } catch (_: Exception) { invalidPeriod() }
        }
    }
}

private fun invalidPeriod(): Nothing = throw AppException("INVALID_PERIOD", "Informe dateFrom e dateTo em YYYY-MM-DD, com início menor ou igual ao fim, sem parâmetros extras.")

internal fun accountStatement(account: JsonObject, rows: List<JsonObject>, period: StatementPeriod, fetchedAt: Instant): JsonObject {
    val currency = account["currency"].stringValue()
    val selected = rows.mapNotNull { tx ->
        val occurredAt = tx["date"].stringValue()
        val day = try {
            if (occurredAt.length == 10) LocalDate.parse(occurredAt) else OffsetDateTime.parse(occurredAt).toLocalDate()
        } catch (_: Exception) { invalidResponse() }
        if (day < period.from || day > period.to) return@mapNotNull null
        val direction = tx["type"].stringValue()
        if (direction !in setOf("CREDIT", "DEBIT")) invalidResponse()
        val original = tx["amount"].decimal()
        val originalCurrency = tx["currencyCode"].stringValue()
        val amount = if (originalCurrency == currency) original.abs()
            else tx["amountInAccountCurrency"]?.takeUnless { it == JsonNull }?.decimal()?.abs()
        buildJsonObject {
            put("id", tx["id"].stringValue()); put("description", tx["description"].stringValue())
            put("date", day.toString()); put("occurredAt", occurredAt)
            put("amount", amount); put("currency", currency); put("direction", direction)
            put("status", tx["status"].optionalString() ?: "UNKNOWN")
            put("originalAmount", original); put("originalCurrency", originalCurrency)
            put("conversionMissing", amount == null)
        }
    }.sortedWith(compareBy({ it["date"].stringValue() }, { it["occurredAt"].stringValue() }, { it["id"].stringValue() }))
    val posted = selected.filter { it["status"].stringValue() == "POSTED" }
    fun direction(rowsToFilter: List<JsonObject>, type: String) = rowsToFilter.filter { it["direction"].stringValue() == type }
    fun summary(lines: List<JsonObject>): JsonObject {
        val inflows = direction(lines, "CREDIT")
        val outflows = direction(lines, "DEBIT")
        fun sum(group: List<JsonObject>): BigDecimal? = if (group.any { it["amount"] == JsonNull }) null
            else group.fold(BigDecimal.ZERO) { total, tx -> total + tx["amount"].decimal() }
        val incoming = sum(inflows)
        val outgoing = sum(outflows)
        return buildJsonObject {
            put("inflowCount", inflows.size); put("inflowTotal", incoming)
            put("outflowCount", outflows.size); put("outflowTotal", outgoing)
            put("netFlow", if (incoming != null && outgoing != null) incoming - outgoing else null)
            put("transactionCount", lines.size)
        }
    }
    return buildJsonObject {
        put("account", account); put("currency", currency); put("fetchedAt", fetchedAt.toString())
        put("period", buildJsonObject { put("dateFrom", period.from.toString()); put("dateTo", period.to.toString()) })
        put("summary", summary(posted))
        put("dailySummary", JsonArray(posted.groupBy { it["date"].stringValue() }.map { (day, lines) ->
            buildJsonObject { put("date", day); summary(lines).forEach { (key, value) -> put(key, value) } }
        }))
        put("inflows", JsonArray(direction(posted, "CREDIT")))
        put("outflows", JsonArray(direction(posted, "DEBIT")))
        put("pending", JsonArray(selected.filter { it["status"].stringValue() == "PENDING" }))
        put("unclassified", JsonArray(selected.filter { it["status"].stringValue() !in setOf("POSTED", "PENDING") }))
        put("warnings", buildJsonArray {
            add("Dados disponíveis no provedor; a consulta não garante cobertura integral do período nem força sincronização bancária.")
            add("Resultado líquido é movimentação, não saldo da conta nem lucro. Transferências e pagamentos de cartão permanecem no extrato.")
            if (selected.any { it["amount"] == JsonNull }) add("Há valores sem conversão; totais afetados ficam null, sem somar moedas diferentes.")
            if (selected.size != posted.size) add("Lançamentos não confirmados não participam dos resumos.")
        })
    }
}
