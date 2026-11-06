package br.com.openfinance.api

import br.com.openfinance.pluggy.ApiRequest
import br.com.openfinance.pluggy.ApiResponse
import br.com.openfinance.pluggy.HttpTransport

const val BILLING_DEMO_ITEM = "00000000-0000-4000-8000-000000000010"
const val BILLING_DEMO_CARD = "00000000-0000-4000-8000-000000000011"
const val BILLING_DEMO_BILL = "00000000-0000-4000-8000-000000000012"

// Dados autorais; nenhum acesso à rede ou às credenciais locais.
class BillingDemoTransport : HttpTransport {
    override fun send(request: ApiRequest): ApiResponse = ApiResponse(200, when (request.uri.path) {
        "/auth" -> """{"apiKey":"offline"}"""
        "/items/$BILLING_DEMO_ITEM" -> """{"id":"$BILLING_DEMO_ITEM","connector":{"isSandbox":true},"status":"UPDATED","executionStatus":"SUCCESS"}"""
        "/accounts" -> """{"page":1,"totalPages":1,"results":[{"id":"$BILLING_DEMO_CARD","itemId":"$BILLING_DEMO_ITEM","name":"Cartão de demonstração","type":"CREDIT","subtype":"CREDIT_CARD","balance":-115.10,"currencyCode":"BRL"}]}"""
        "/bills" -> """{"page":1,"totalPages":1,"results":[{"id":"$BILLING_DEMO_BILL","dueDate":"2026-11-10T00:00:00","totalAmount":115.10,"totalAmountCurrencyCode":"BRL"}]}"""
        "/v2/transactions" -> if (request.uri.rawQuery.contains("after="))
            """{"results":[${tx("refund", "Estorno exemplo", "CREDIT", "10.00", "2026-10-30", BILLING_DEMO_BILL)}],"next":null}"""
        else """{"results":[${tx("parking", "Estacionamento presencial", "DEBIT", "25.00", "2026-10-28", BILLING_DEMO_BILL)},${tx("purchase", "Compra parcelada", "DEBIT", "100.10", "2026-10-29", BILLING_DEMO_BILL, ",\"installmentNumber\":2,\"totalInstallments\":3")},${tx("other-bill", "Outra fatura", "DEBIT", "900.00", "2026-10-29", "other")}],"next":"?accountId=$BILLING_DEMO_CARD&after=page2"}"""
        else -> throw IllegalArgumentException("Rota não prevista na demonstração.")
    })
    private fun tx(id: String, description: String, type: String, amount: String, date: String, bill: String, extra: String = ""): String =
        """{"id":"$id","accountId":"$BILLING_DEMO_CARD","description":"$description","type":"$type","amount":$amount,"date":"$date","currencyCode":"BRL","status":"POSTED","creditCardMetadata":{"billId":"$bill"$extra}}"""
}
