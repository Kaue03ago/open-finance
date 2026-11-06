package br.com.openfinance.pluggy

import br.com.openfinance.AppException
import br.com.openfinance.domain.Account
import br.com.openfinance.domain.Extraction
import br.com.openfinance.domain.FinanceProvider
import br.com.openfinance.domain.Transaction
import br.com.openfinance.invalidResponse
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

class PluggyProvider(private val client: PluggyClient) : FinanceProvider {
    override fun extractSandbox(itemId: String): Extraction {
        val item = client.get("/items/${encode(itemId)}").objectValue()
        if (item["id"].stringValue() != itemId) invalidResponse()
        if (item["connector"].objectValue()["isSandbox"] != JsonPrimitive(true)) {
            throw AppException("SANDBOX_ONLY", "Item recusado: esta versão aceita apenas conectores explicitamente marcados como sandbox.")
        }
        if (item["status"].stringValue() != "UPDATED" || item["executionStatus"].stringValue() != "SUCCESS") {
            throw AppException("ITEM_NOT_READY", "Sandbox ainda não concluiu a coleta com sucesso. Confira o item no Dashboard e execute novamente após a conclusão.")
        }
        val accounts = accounts(itemId)
        return Extraction(accounts, accounts.flatMap { transactions(it.externalId) })
    }

    private fun accounts(itemId: String): List<Account> {
        val accounts = mutableListOf<Account>()
        val ids = mutableSetOf<String>()
        for (page in 1..MAX_PAGES) {
            val query = "itemId=${encode(itemId)}" + if (page > 1) "&page=$page" else ""
            val data = client.get("/accounts?$query").objectValue()
            val rows = data["results"].arrayValue()
            val totalPages = data["totalPages"].integerValue()
            if (data["page"].integerValue() != page || totalPages < 0) invalidResponse()
            if (if (totalPages == 0) rows.isNotEmpty() || page != 1 else totalPages < page) invalidResponse()
            rows.forEach { row ->
                val account = normalizeAccount(row, itemId)
                if (!ids.add(account.externalId)) invalidResponse()
                accounts.add(account)
            }
            if (page >= totalPages) return accounts
        }
        pageLimit()
    }

    private fun transactions(accountId: String): List<Transaction> {
        val transactions = mutableListOf<Transaction>()
        var query = "?accountId=${encode(accountId)}"
        val queries = mutableSetOf<String>()
        val ids = mutableSetOf<String>()
        repeat(MAX_PAGES) {
            if (!queries.add(query)) invalidResponse()
            val data = client.get("/v2/transactions$query").objectValue()
            data["results"].arrayValue().forEach { row ->
                val tx = normalizeTransaction(row, accountId)
                if (!ids.add(tx.externalId)) invalidResponse()
                transactions.add(tx)
            }
            if (data["next"] == JsonNull) return transactions
            val next = data["next"].stringValue()
            if (!next.startsWith('?') || '#' in next) invalidResponse()
            val parameters = try {
                next.drop(1).split('&').map { parameter ->
                    val parts = parameter.split('=', limit = 2)
                    URLDecoder.decode(parts[0], Charsets.UTF_8) to URLDecoder.decode(parts.getOrElse(1) { "" }, Charsets.UTF_8)
                }.groupBy({ it.first }, { it.second })
            } catch (_: IllegalArgumentException) {
                invalidResponse()
            }
            if (parameters["accountId"] != listOf(accountId) || parameters["after"]?.size != 1 ||
                parameters["after"]?.singleOrNull().isNullOrBlank()
            ) invalidResponse()
            query = next // Cursor opaco: manter a query original, sem seguir URLs externas.
        }
        pageLimit()
    }

    private fun pageLimit(): Nothing = throw AppException("PAGE_LIMIT", "Limite de páginas excedido. Nenhum JSON parcial foi emitido.")

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)

    private companion object {
        const val MAX_PAGES = 10_000
    }
}
