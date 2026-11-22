package br.com.openfinance

import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import kotlinx.serialization.json.*
import java.net.URI
import java.net.http.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class UnifiedCardsTest {
    @Test fun `http supports single multiple and invalid selections`() {
        LocalApi(ConnectionRegistry.demo(), 0).use { api ->
            api.start()
            val client = HttpClient.newHttpClient()
            fun get(query: String) = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}/api/v1/cards/unified$query")).GET().build(), HttpResponse.BodyHandlers.ofString())
            val response = get("?connectionIds=demo-1,demo-2")
            assertEquals(200, response.statusCode())
            val body = Json.parseToJsonElement(response.body()).jsonObject
            assertEquals("COMPLETE", body["status"]!!.jsonPrimitive.content)
            assertEquals(setOf("demo-1", "demo-2"), body["cards"]!!.jsonArray.map { it.jsonObject["connectionId"]!!.jsonPrimitive.content }.toSet())
            assertFalse(response.body().contains("itemId"))
            assertEquals(1, Json.parseToJsonElement(get("?connectionIds=demo-2").body()).jsonObject["cards"]!!.jsonArray.size)
            for (query in listOf("", "?connectionIds=", "?connectionIds=demo-1,demo-1", "?connectionIds=demo-1&extra=x", "?connectionIds=demo-1&connectionIds=demo-2")) assertEquals(400, get(query).statusCode())
            assertEquals(404, get("?connectionIds=demo-1,unknown").statusCode())
        }
    }

    @Test fun `partial failures preserve successful cards and sanitize provider errors`() {
        val config = Config("fake", "fake", BILLING_DEMO_ITEM)
        val failed = BillingService(config, PluggyClient(config, HttpTransport { throw IllegalStateException("private detail") }))
        val healthy = ConnectionRegistry.demo().service("demo-1")
        val registry = ConnectionRegistry(listOf(BankConnection("bad", "Offline", "") to failed, BankConnection("good", "Online", "") to healthy))
        val partial = UnifiedCards(registry).report("connectionIds=bad,good")
        assertEquals("PARTIAL", partial["status"]!!.jsonPrimitive.content)
        assertEquals(1, partial["cards"]!!.jsonArray.size)
        assertFalse(partial.toString().contains("private detail"))
        val failure = UnifiedCards(registry).report("connectionIds=bad")
        assertEquals("FAILED", failure["status"]!!.jsonPrimitive.content)
        assertTrue(failure["cards"]!!.jsonArray.isEmpty())
        val emptyConfig = Config("fake", "fake", DEMO_ITEM)
        val empty = BillingService(emptyConfig, PluggyClient(emptyConfig, DemoTransport()))
        val result = UnifiedCards(ConnectionRegistry.single(empty)).report("connectionIds=default")
        assertEquals("NO_CARDS", result["connections"]!!.jsonArray.single().jsonObject["status"]!!.jsonPrimitive.content)
    }
}
