package br.com.openfinance

import br.com.openfinance.pluggy.ApiRequest
import br.com.openfinance.pluggy.ApiResponse
import br.com.openfinance.pluggy.HttpTransport

const val DEMO_ITEM = "00000000-0000-4000-8000-000000000001"
private const val DEMO_ACCOUNT = "00000000-0000-4000-8000-000000000002"

// Fixtures autorais. Nenhuma resposta deste transporte veio de uma chamada à Pluggy.
class DemoTransport : HttpTransport {
    override fun send(request: ApiRequest): ApiResponse = ApiResponse(200, when (request.uri.path) {
        "/auth" -> """{"apiKey":"offline-demo-key"}"""
        "/items/$DEMO_ITEM" -> """{"id":"$DEMO_ITEM","connector":{"isSandbox":true},"status":"UPDATED","executionStatus":"SUCCESS"}"""
        "/accounts" -> """{"page":1,"total":1,"totalPages":1,"results":[{"id":"$DEMO_ACCOUNT","itemId":"$DEMO_ITEM","name":"Conta fictícia local","type":"BANK","balance":925.1,"currencyCode":"BRL"}]}"""
        "/v2/transactions" -> {
            val second = request.uri.rawQuery.contains("after=")
            val id = if (second) "fixture-expense" else "fixture-income"
            val description = if (second) "Compra exemplo" else "Receita exemplo"
            val amount = if (second) "-74.9" else "1000"
            val type = if (second) "DEBIT" else "CREDIT"
            val category = if (second) "\"Alimentação\"" else "null"
            val next = if (second) "null" else "\"?accountId=$DEMO_ACCOUNT&after=fixture-page-2\""
            """{"results":[{"id":"$id","accountId":"$DEMO_ACCOUNT","date":"2026-10-30T00:00:00.000Z","description":"$description","amount":$amount,"type":"$type","currencyCode":"BRL","category":$category,"status":"POSTED"}],"next":$next}"""
        }
        else -> error("Rota inexistente na fixture.")
    })
}
