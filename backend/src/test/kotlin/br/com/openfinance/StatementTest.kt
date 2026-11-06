package br.com.openfinance
import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import java.time.Instant
import java.net.URI
import java.net.http.*
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class StatementTest {
    private fun service(): BillingService {
        val config = Config("offline", "offline", DEMO_ITEM)
        return BillingService(config, PluggyClient(config, DemoTransport()))
    }
    @Test fun `account extraction scopes dates and sums all cursor pages`() {
        val service = service()
        val id = service.accounts().single()["id"]!!.jsonPrimitive.content
        val result = service.statement(id, StatementPeriod.parse("dateFrom=2026-10-30&dateTo=2026-10-30"))
        assertEquals("925.1", result["summary"]!!.jsonObject["netFlow"]!!.jsonPrimitive.content)
        assertEquals(1, result["inflows"]!!.jsonArray.size)
        assertEquals(1, result["outflows"]!!.jsonArray.size)
        assertEquals(1, result["dailySummary"]!!.jsonArray.size)
        val empty = service.statement(id, StatementPeriod.parse("dateFrom=2026-10-31&dateTo=2026-11-01"))
        assertEquals(0, empty["summary"]!!.jsonObject["transactionCount"]!!.jsonPrimitive.int)
        assertThrows(AppException::class.java) { service.statement("other", StatementPeriod.parse("dateFrom=2026-10-01&dateTo=2026-10-31")) }
    }
    @Test fun `invalid dates duplicate parameters missing and reversed periods fail`() {
        listOf(null, "", "dateFrom=2026-02-30&dateTo=2026-03-01", "dateFrom=2026-11-01&dateTo=2026-10-01", "dateFrom=2026-10-01&dateFrom=2026-10-02", "dateFrom=2026-10-01&dateTo=2026-10-31&extra=x").forEach {
            assertEquals("INVALID_PERIOD", assertThrows(AppException::class.java) { StatementPeriod.parse(it) }.code)
        }
    }
    @Test fun `pending unknown statuses and currencies never inflate confirmed totals`() {
        val account = Json.parseToJsonElement("""{"currency":"BRL"}""").jsonObject
        fun row(id: String, status: String, currency: String) = Json.parseToJsonElement("""{"id":"$id","date":"2026-10-30T23:00:00-03:00","description":"Fictício","type":"CREDIT","amount":10.25,"currencyCode":"$currency","status":"$status"}""").jsonObject
        val result = accountStatement(account, listOf(row("a", "POSTED", "USD"), row("b", "PENDING", "BRL"), row("c", "UNKNOWN", "BRL")), StatementPeriod.parse("dateFrom=2026-10-30&dateTo=2026-10-30"), Instant.EPOCH)
        assertEquals(JsonNull, result["summary"]!!.jsonObject["inflowTotal"])
        assertEquals(1, result["summary"]!!.jsonObject["transactionCount"]!!.jsonPrimitive.int)
        assertEquals(1, result["pending"]!!.jsonArray.size)
        assertEquals(1, result["unclassified"]!!.jsonArray.size)
    }
    @Test fun `http exposes accounts statement and validates query`() {
        LocalApi(service(), 0).use { api ->
            api.start()
            fun get(path: String) = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).GET().build(), HttpResponse.BodyHandlers.ofString())
            val accounts = get("/api/v1/accounts")
            assertEquals(200, accounts.statusCode())
            val id = Json.parseToJsonElement(accounts.body()).jsonArray.single().jsonObject["id"]!!.jsonPrimitive.content
            assertEquals(200, get("/api/v1/accounts/$id/statement?dateFrom=2026-10-30&dateTo=2026-10-30").statusCode())
            assertEquals(400, get("/api/v1/accounts/$id/statement").statusCode())
            assertEquals(400, get("/api/v1/accounts/$id/statement?dateFrom=x&dateTo=y").statusCode())
        }
    }
}
