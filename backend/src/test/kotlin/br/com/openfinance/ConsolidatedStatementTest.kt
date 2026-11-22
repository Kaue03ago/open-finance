package br.com.openfinance

import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import kotlinx.serialization.json.*
import java.net.URI
import java.net.http.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class ConsolidatedStatementTest {
    private val period = StatementPeriod.parse("dateFrom=2026-10-01&dateTo=2026-10-31")
    private fun service(transform: (ApiRequest, String) -> String = { _, body -> body }): BillingService {
        val config = Config("fake", "fake", DEMO_ITEM)
        return BillingService(config, PluggyClient(config, HttpTransport { req -> ApiResponse(200, transform(req, DemoTransport().send(req).body)) }))
    }
    private fun registry(vararg services: BillingService) = ConnectionRegistry(services.mapIndexed { i, service -> BankConnection("bank-$i", "Banco $i", "") to service })
    private fun query(vararg ids: String) = ConsolidatedQuery(ids.toList(), period)

    @Test fun `multiple selections preserve origins sum posted amounts and group days`() {
        val report = ConsolidatedStatement(registry(service(), service())).report(query("bank-0", "bank-1"))
        assertEquals("COMPLETE", report["status"]!!.jsonPrimitive.content)
        val summary = report["summaryByCurrency"]!!.jsonArray.single().jsonObject
        assertEquals(4, summary["transactionCount"]!!.jsonPrimitive.int)
        assertEquals(1850.2, summary["netFlow"]!!.jsonPrimitive.double)
        assertEquals(1, report["dailySummary"]!!.jsonArray.size)
        assertEquals(setOf("bank-0", "bank-1"), report["inflows"]!!.jsonArray.map { it.jsonObject["connectionId"]!!.jsonPrimitive.content }.toSet())
        assertTrue(report["inflows"]!!.jsonArray.all { it.jsonObject.containsKey("accountId") })
        val single = ConsolidatedStatement(registry(service(),service())).report(query("bank-1"))
        assertEquals(1, single["connections"]!!.jsonArray.size)
        assertEquals(1, single["inflows"]!!.jsonArray.size)
    }

    @Test fun `different currencies are never merged and missing conversion nulls affected totals`() {
        val usd = service { _, body -> body.replace("BRL", "USD") }
        val report = ConsolidatedStatement(registry(service(), usd)).report(query("bank-0", "bank-1"))
        assertEquals(setOf("BRL", "USD"), report["summaryByCurrency"]!!.jsonArray.map { it.jsonObject["currency"]!!.jsonPrimitive.content }.toSet())
        assertEquals(2, report["dailySummary"]!!.jsonArray.size)
        val missing = service { req, body -> if(req.uri.path == "/v2/transactions") body.replace("BRL", "USD") else body }
        val unresolved = ConsolidatedStatement(registry(service(), missing)).report(query("bank-0", "bank-1"))
        assertEquals(JsonNull, unresolved["summaryByCurrency"]!!.jsonArray.single().jsonObject["netFlow"])
        assertEquals(4, unresolved["summaryByCurrency"]!!.jsonArray.single().jsonObject["transactionCount"]!!.jsonPrimitive.int)
    }

    @Test fun `partial total omits failed banks and all failed never returns zero summaries`() {
        val failed = service { _, _ -> throw IllegalStateException("private detail") }
        val registry = registry(service(), failed)
        val partial = ConsolidatedStatement(registry).report(query("bank-0", "bank-1"))
        assertEquals("PARTIAL", partial["status"]!!.jsonPrimitive.content)
        assertEquals(2, partial["summaryByCurrency"]!!.jsonArray.single().jsonObject["transactionCount"]!!.jsonPrimitive.int)
        assertEquals(JsonNull, partial["connections"]!!.jsonArray[1].jsonObject["summaryByCurrency"])
        assertFalse(partial.toString().contains("private detail"))
        val allFailed = ConsolidatedStatement(registry).report(query("bank-1"))
        assertEquals("FAILED", allFailed["status"]!!.jsonPrimitive.content)
        assertTrue(allFailed["summaryByCurrency"]!!.jsonArray.isEmpty())
    }

    @Test fun `pending data stays outside totals and empty success differs from failures`() {
        val pending = service { req, body -> if(req.uri.path == "/v2/transactions") body.replace("POSTED", "PENDING") else body }
        val report = ConsolidatedStatement(registry(pending)).report(query("bank-0"))
        assertEquals(2, report["pending"]!!.jsonArray.size)
        assertEquals(0, report["summaryByCurrency"]!!.jsonArray.single().jsonObject["transactionCount"]!!.jsonPrimitive.int)
        assertEquals("COMPLETE", report["status"]!!.jsonPrimitive.content)
        val noAccounts = service { req, body -> if(req.uri.path == "/accounts") """{"page":1,"totalPages":0,"results":[]}""" else body }
        val empty = ConsolidatedStatement(registry(noAccounts)).report(query("bank-0"))
        assertEquals("NO_ACCOUNTS", empty["connections"]!!.jsonArray.single().jsonObject["status"]!!.jsonPrimitive.content)
        assertEquals(false, empty["partial"]!!.jsonPrimitive.boolean)
    }

    @Test fun `failure of a second account discards already collected rows of that bank`() {
        val brokenBank = service { req, body ->
            if (req.uri.path != "/accounts") body else {
                val payload = Json.parseToJsonElement(body).jsonObject
                val original = payload["results"]!!.jsonArray.single().jsonObject
                val second = JsonObject(original + ("id" to JsonPrimitive("second-account")))
                JsonObject(payload + ("results" to JsonArray(listOf(original, second)))).toString()
            }
        }
        // The fixture returns rows belonging to the original account when second-account is queried.
        val report = ConsolidatedStatement(registry(brokenBank, service())).report(query("bank-0", "bank-1"))
        assertEquals("PARTIAL", report["status"]!!.jsonPrimitive.content)
        assertEquals("FAILED", report["connections"]!!.jsonArray.first().jsonObject["status"]!!.jsonPrimitive.content)
        assertEquals(1, report["inflows"]!!.jsonArray.size)
        assertTrue(report["inflows"]!!.jsonArray.all { it.jsonObject["connectionId"]!!.jsonPrimitive.content == "bank-1" })
        assertEquals(925.1, report["summaryByCurrency"]!!.jsonArray.single().jsonObject["netFlow"]!!.jsonPrimitive.double)
    }

    @Test fun `invalid and duplicate selections fail before fetching and http route supports subsets`() {
        for (q in listOf(null,"", "connectionIds=&dateFrom=2026-10-01&dateTo=2026-10-31", "connectionIds=a,a&dateFrom=2026-10-01&dateTo=2026-10-31", "connectionIds=a&connectionIds=b&dateFrom=2026-10-01&dateTo=2026-10-31")) {
            assertEquals("INVALID_QUERY", assertThrows(AppException::class.java) { ConsolidatedQuery.parse(q) }.code)
        }
        assertEquals("INVALID_PERIOD", assertThrows(AppException::class.java) { ConsolidatedQuery.parse("connectionIds=a&dateFrom=2026-10-31&dateTo=2026-10-01") }.code)
        var calls = 0
        val reg = registry(service { _, body -> calls++; body })
        assertEquals("NOT_FOUND", assertThrows(AppException::class.java) { ConsolidatedStatement(reg).report(query("bank-0", "unknown")) }.code)
        assertEquals(0, calls)
        LocalApi(ConnectionRegistry.demo(), 0).use { api ->
            api.start()
            val client = HttpClient.newHttpClient()
            fun get(path: String) = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).GET().build(), HttpResponse.BodyHandlers.ofString())
            val response = get("/api/v1/statements?connectionIds=demo-1%2Cdemo-2&dateFrom=2026-11-01&dateTo=2026-11-30")
            assertEquals(200, response.statusCode())
            val summary = Json.parseToJsonElement(response.body()).jsonObject["summaryByCurrency"]!!.jsonArray.single().jsonObject
            assertEquals(2950, summary["netFlow"]!!.jsonPrimitive.int)
            assertEquals(400, get("/api/v1/statements").statusCode())
            assertEquals(404, get("/api/v1/statements?connectionIds=unknown&dateFrom=2026-11-01&dateTo=2026-11-30").statusCode())
        }
    }
}
