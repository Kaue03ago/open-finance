package br.com.openfinance

import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import java.net.URI
import java.net.http.*
import java.io.ByteArrayInputStream
import kotlinx.serialization.json.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class ConnectionsTest {
    @Test fun `configuration validates structure duplicates and hides sensitive values`() {
        val row = """{"id":"bank-a","name":"Banco A","itemId":"$BILLING_DEMO_ITEM"}"""
        assertEquals("bank-a", ConnectionRegistry.parse("""{"connections":[$row]}""").single().id)
        for (body in listOf("{}", "bad", """{"connections":[]}""", """{"connections":[$row,$row]}""",
            """{"connections":[${row.replace("bank-a", "../unsafe")}]}""",
            """{"connections":[${row.replace(BILLING_DEMO_ITEM, "PRIVATE")}]}""")) {
            val error = assertThrows(AppException::class.java) { ConnectionRegistry.parse(body) }
            assertEquals("INVALID_CONNECTIONS", error.code)
            assertFalse(error.message.contains("PRIVATE"))
        }
    }

    @Test fun `http scopes accounts statements bills exports and lists only public connection fields`() {
        LocalApi(ConnectionRegistry.demo(), 0).use { api ->
            api.start()
            val client = HttpClient.newHttpClient()
            fun get(path: String) = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
            fun json(path: String): JsonElement {
                val response = get(path); assertEquals(200, response.statusCode())
                return Json.parseToJsonElement(response.body().toString(Charsets.UTF_8))
            }
            val connections = json("/api/v1/connections").jsonArray
            assertEquals(2, connections.size)
            assertEquals(setOf("id", "name"), connections.first().jsonObject.keys)
            assertFalse(connections.toString().contains(BILLING_DEMO_ITEM))
            assertEquals(200, get("/health").statusCode())
            assertEquals(400, get("/api/v1/cards").statusCode())
            assertEquals(404, get("/api/v1/connections/unknown/cards").statusCode())
            var firstBill = ""
            var firstAccount = ""
            for (index in 1..2) {
                val base = "/api/v1/connections/demo-$index"
                val card = json("$base/cards").jsonArray.single().jsonObject
                assertTrue(card["name"]!!.jsonPrimitive.content.contains("Banco $index"))
                val cardId = card["id"]!!.jsonPrimitive.content
                val accountId = json("$base/accounts").jsonArray.single().jsonObject["id"]!!.jsonPrimitive.content
                val billId = json("$base/cards/$cardId/bills").jsonArray.single().jsonObject["id"]!!.jsonPrimitive.content
                val report = json("$base/bills/$billId/transactions").jsonObject
                assertEquals(cardId, report["card"]!!.jsonObject["id"]!!.jsonPrimitive.content)
                val statement = json("$base/accounts/$accountId/statement?dateFrom=2026-11-01&dateTo=2026-11-30").jsonObject
                assertEquals(index * 1000, statement["summary"]!!.jsonObject["inflowTotal"]!!.jsonPrimitive.int)
                val export = get("$base/bills/$billId/export?format=xlsx")
                assertEquals(200, export.statusCode())
                XSSFWorkbook(ByteArrayInputStream(export.body())).use { assertEquals(3, it.getSheetAt(0).lastRowNum) }
                if (index == 1) { firstBill = billId; firstAccount = accountId }
                else {
                    assertEquals(404, get("$base/bills/$firstBill/export").statusCode())
                    assertEquals(404, get("$base/accounts/$firstAccount/statement?dateFrom=2026-11-01&dateTo=2026-11-30").statusCode())
                }
            }
        }
    }

    @Test fun `one failing bank does not prevent connection listing or other bank reads`() {
        val failingConfig = Config("fake", "fake", BILLING_DEMO_ITEM)
        val failed = BillingService(failingConfig, PluggyClient(failingConfig, HttpTransport { throw IllegalStateException("offline") }))
        val healthy = ConnectionRegistry.demo().service("demo-2")
        val registry = ConnectionRegistry(listOf(BankConnection("bad", "Offline", "") to failed, BankConnection("good", "Online", "") to healthy))
        assertEquals(2, registry.list().size)
        assertThrows(AppException::class.java) { registry.service("bad").cards() }
        assertEquals(1, registry.service("good").cards().size)
        assertThrows(AppException::class.java) { registry.service(null) }
        assertSame(healthy, ConnectionRegistry.single(healthy).service(null))
    }
}
