package br.com.openfinance

import br.com.openfinance.pluggy.ApiRequest
import br.com.openfinance.pluggy.ApiResponse
import br.com.openfinance.pluggy.HttpTransport
import br.com.openfinance.pluggy.PluggyClient
import br.com.openfinance.pluggy.PluggyProvider
import br.com.openfinance.pluggy.normalizeTransaction
import java.time.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class PluggyTest {
    private val config = Config("test-client", "test-secret", DEMO_ITEM)
    private val ready = """{"id":"$DEMO_ITEM","connector":{"isSandbox":true},"status":"UPDATED","executionStatus":"SUCCESS"}"""
    private fun account(id: String = "account-1") = """{"id":"$id","itemId":"$DEMO_ITEM","name":"Fake","type":"BANK","balance":100,"currencyCode":"BRL","owner":"PRIVATE","taxNumber":"PRIVATE"}"""
    private fun transaction(overrides: Map<String, JsonElement> = emptyMap()): JsonObject = JsonObject(Json.parseToJsonElement(
        """{"id":"tx-1","accountId":"account-1","date":"2026-10-30T00:00:00.000Z","description":"Example","amount":74.9,"type":"DEBIT","currencyCode":"BRL","status":"POSTED"}""",
    ).jsonObject + overrides)

    private class FakeTransport(val route: (ApiRequest) -> String) : HttpTransport {
        val calls = mutableListOf<ApiRequest>()
        override fun send(request: ApiRequest): ApiResponse {
            calls.add(request)
            return ApiResponse(200, if (request.uri.path == "/auth") """{"apiKey":"test-token"}""" else route(request))
        }
    }

    private fun errorCode(code: String, block: () -> Unit) {
        assertEquals(code, assertThrows(AppException::class.java, block).code)
    }

    @Test
    fun `authentication pagination opaque cursor normalization and personal fields`() {
        val next = "?accountId=account-1&after=a%2Bb%3D%2F"
        val transport = FakeTransport { request ->
            when (request.uri.path) {
                "/items/$DEMO_ITEM" -> ready
                "/accounts" -> {
                    val page = if (request.uri.rawQuery.contains("page=2")) 2 else 1
                    """{"page":$page,"totalPages":2,"results":[${account("account-$page")}]}"""
                }
                else -> when {
                    request.uri.rawQuery.contains("account-2") -> """{"results":[],"next":null}"""
                    request.uri.rawQuery.contains("after=") -> """{"results":[${transaction(mapOf("id" to JsonPrimitive("tx-2"), "amount" to JsonPrimitive(-50), "type" to JsonPrimitive("CREDIT"), "status" to JsonPrimitive("PENDING")))}],"next":null}"""
                    else -> """{"results":[${transaction()}],"next":"$next"}"""
                }
            }
        }
        val result = PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM)
        assertEquals(2, result.accounts.size)
        assertEquals(listOf(-74.9, 50.0), result.transactions.map { it.amount })
        assertEquals("PENDING", result.transactions[1].status)
        assertEquals(74.9, result.transactions[0].providerAmount)
        assertEquals(null, result.transactions[0].category)
        assertFalse(outputJson.encodeToString(result.accounts).contains("PRIVATE"))
        assertTrue(transport.calls.any { "?${it.uri.rawQuery}" == next })
        assertEquals(setOf("clientId", "clientSecret"), Json.parseToJsonElement(transport.calls.first().body!!).jsonObject.keys)
        assertEquals(1, transport.calls.count { it.method == "POST" })
        transport.calls.drop(1).forEach {
            assertEquals("GET", it.method)
            assertEquals("test-token", it.headers["X-API-KEY"])
            assertEquals("https", it.uri.scheme)
            assertEquals("api.pluggy.ai", it.uri.host)
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["false", "null", "\"true\""])
    fun `only boolean true authorizes sandbox`(sandbox: String) {
        val transport = FakeTransport { ready.replace("\"isSandbox\":true", "\"isSandbox\":$sandbox") }
        errorCode("SANDBOX_ONLY") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
        assertEquals(2, transport.calls.size)
    }

    @ParameterizedTest
    @ValueSource(strings = ["UPDATING", "LOGIN_ERROR", "WAITING_USER_INPUT"])
    fun `incomplete items are rejected before reading accounts`(status: String) {
        val transport = FakeTransport { ready.replace("UPDATED", status) }
        errorCode("ITEM_NOT_READY") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
        assertEquals(2, transport.calls.size)
    }

    @Test
    fun `partial collection is rejected`() {
        val transport = FakeTransport { ready.replace("SUCCESS", "PARTIAL_SUCCESS") }
        errorCode("ITEM_NOT_READY") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "https://evil.example/?secret=1", "?accountId=another&after=x", "?accountId=account-1",
        "?accountId=account-1&accountId=another&after=x", "?accountId=account-1&after=x&after=y",
        "?accountId=account-1&after=%ZZ", "?accountId=account-1&after=x#fragment",
    ])
    fun `invalid cursors cannot change the account or destination`(next: String) {
        val transport = FakeTransport {
            when (it.uri.path) {
                "/items/$DEMO_ITEM" -> ready
                "/accounts" -> """{"page":1,"totalPages":1,"results":[${account()}]}"""
                else -> """{"results":[],"next":"$next"}"""
            }
        }
        errorCode("INVALID_RESPONSE") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
        assertEquals(4, transport.calls.size)
    }

    @Test
    fun `repeated cursor terminates without infinite loop`() {
        val transport = FakeTransport {
            when (it.uri.path) {
                "/items/$DEMO_ITEM" -> ready
                "/accounts" -> """{"page":1,"totalPages":1,"results":[${account()}]}"""
                else -> """{"results":[],"next":"?accountId=account-1&after=repeated"}"""
            }
        }
        errorCode("INVALID_RESPONSE") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
        assertEquals(5, transport.calls.size)
    }

    @Test
    fun `missing next is not silently treated as end of results`() {
        val transport = FakeTransport {
            when (it.uri.path) {
                "/items/$DEMO_ITEM" -> ready
                "/accounts" -> """{"page":1,"totalPages":1,"results":[${account()}]}"""
                else -> """{"results":[]}"""
            }
        }
        errorCode("INVALID_RESPONSE") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
    }

    @Test
    fun `duplicate transactions reject the whole snapshot`() {
        val transport = FakeTransport {
            when (it.uri.path) {
                "/items/$DEMO_ITEM" -> ready
                "/accounts" -> """{"page":1,"totalPages":1,"results":[${account()}]}"""
                else -> """{"results":[${transaction()},${transaction()}],"next":null}"""
            }
        }
        errorCode("INVALID_RESPONSE") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
    }

    @Test
    fun `accounts endpoint that ignores requested page is rejected`() {
        val transport = FakeTransport {
            if (it.uri.path.startsWith("/items/")) ready else """{"page":1,"totalPages":2,"results":[${account()}]}"""
        }
        errorCode("INVALID_RESPONSE") { PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM) }
    }

    @Test
    fun `completed empty collection is accepted`() {
        val transport = FakeTransport {
            if (it.uri.path.startsWith("/items/")) ready else """{"page":1,"totalPages":0,"results":[]}"""
        }
        assertTrue(PluggyProvider(PluggyClient(config, transport)).extractSandbox(DEMO_ITEM).transactions.isEmpty())
    }

    @Test
    fun `bank card refund and zero amounts use direction not raw sign`() {
        for (amount in listOf(74.9, -74.9)) {
            assertEquals(-74.9, normalizeTransaction(transaction(mapOf("amount" to JsonPrimitive(amount))), "account-1").amount)
            assertEquals(74.9, normalizeTransaction(transaction(mapOf("amount" to JsonPrimitive(amount), "type" to JsonPrimitive("CREDIT"))), "account-1").amount)
        }
        assertEquals(0.0, normalizeTransaction(transaction(mapOf("amount" to JsonPrimitive(0))), "account-1").amount)
    }

    @Test
    fun `invalid transaction fields are rejected`() {
        val invalidFields = listOf(
            "accountId" to JsonPrimitive("other"), "amount" to JsonPrimitive("74.9"), "amount" to JsonNull,
            "type" to JsonPrimitive("UNKNOWN"), "date" to JsonPrimitive("invalid"),
            "date" to JsonPrimitive("2026-02-30"), "status" to JsonPrimitive("UNKNOWN"),
        )
        invalidFields.forEach { (field, value) ->
            errorCode("INVALID_RESPONSE") { normalizeTransaction(transaction(mapOf(field to value)), "account-1") }
        }
    }

    @Test
    fun `401 refreshes authentication exactly once`() {
        var auth = 0
        var reads = 0
        val client = PluggyClient(config, HttpTransport {
            if (it.uri.path == "/auth") ApiResponse(200, """{"apiKey":"token-${++auth}"}""") else {
                reads++
                ApiResponse(401, "PRIVATE test-secret")
            }
        })
        errorCode("HTTP_401") { client.get("/items/$DEMO_ITEM") }
        assertEquals(2, auth)
        assertEquals(2, reads)
    }

    @Test
    fun `429 and 503 retry with bounded delays and Retry-After`() {
        var reads = 0
        val waits = mutableListOf<Long>()
        val client = PluggyClient(config, HttpTransport {
            if (it.uri.path == "/auth") ApiResponse(200, """{"apiKey":"token"}""") else when (++reads) {
                1 -> ApiResponse(429, "", mapOf("retry-after" to "1"))
                2 -> ApiResponse(503, "")
                else -> ApiResponse(200, """{"ok":true}""")
            }
        }, sleep = { waits.add(it) })
        assertEquals(JsonPrimitive(true), client.get("/items/$DEMO_ITEM").jsonObject["ok"])
        assertEquals(listOf(1000L, 500L), waits)
    }

    @Test
    fun `http date Retry-After is honored`() {
        var attempts = 0
        val waits = mutableListOf<Long>()
        val client = PluggyClient(config, HttpTransport {
            if (++attempts == 1) ApiResponse(429, "", mapOf("Retry-After" to "Sun, 1 Nov 2026 12:00:02 GMT"))
            else ApiResponse(200, """{"apiKey":"token"}""")
        }, sleep = { waits.add(it) }, now = { Instant.parse("2026-11-01T12:00:00Z") })
        client.get("/items/$DEMO_ITEM")
        assertEquals(listOf(2000L), waits)
    }

    @Test
    fun `long Retry-After exits without retrying early`() {
        var calls = 0
        val client = PluggyClient(config, HttpTransport {
            calls++
            ApiResponse(429, "", mapOf("Retry-After" to "120"))
        }, sleep = { error("Should not sleep") })
        errorCode("RETRY_LATER") { client.get("/items/$DEMO_ITEM") }
        assertEquals(1, calls)
    }

    @Test
    fun `503 stops after three attempts`() {
        var calls = 0
        val client = PluggyClient(config, HttpTransport { calls++; ApiResponse(503, "test-secret") }, sleep = {})
        errorCode("HTTP_503") { client.get("/items/$DEMO_ITEM") }
        assertEquals(3, calls)
    }

    @Test
    fun `network and provider errors do not expose secrets`() {
        for (transport in listOf(
            HttpTransport { ApiResponse(403, "PRIVATE test-secret") },
            HttpTransport { throw IllegalStateException("PRIVATE test-secret") },
        )) {
            val error = assertThrows(AppException::class.java) { PluggyClient(config, transport).get("/items/$DEMO_ITEM") }
            assertFalse(error.toString().contains("PRIVATE"))
            assertFalse(error.toString().contains("test-secret"))
            assertEquals(null, error.cause)
        }
    }

    @Test
    fun `invalid JSON fails safely`() {
        errorCode("INVALID_RESPONSE") { PluggyClient(config, HttpTransport { ApiResponse(200, "not-json SECRET") }).get("/items/$DEMO_ITEM") }
    }

    @Test
    fun `unsupported paths are rejected before any request`() {
        val client = PluggyClient(config, HttpTransport { error("Should not send") })
        listOf("https://evil.example", "/payments/requests", "/items/../auth").forEach { path ->
            errorCode("INVALID_RESPONSE") { client.get(path) }
        }
    }

    @Test
    fun `demo exercises the adapter with two local pages`() {
        val result = PluggyProvider(PluggyClient(config, DemoTransport())).extractSandbox(DEMO_ITEM)
        assertEquals(listOf(1000.0, -74.9), result.transactions.map { it.amount })
    }
}
