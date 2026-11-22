package br.com.openfinance

import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class OpenBillTest {
    private fun service(foreign: Boolean = false): BillingService {
        val config = Config("fake", "fake", BILLING_DEMO_ITEM)
        val transport = HttpTransport { req ->
            val original = BillingDemoTransport().send(req)
            if (req.uri.path != "/v2/transactions") original else {
                val data = Json.parseToJsonElement(original.body).jsonObject
                val rows = data.getValue("results").jsonArray.map { element ->
                    val tx = element.jsonObject
                    val id = tx.getValue("id").jsonPrimitive.content
                    if (id == "other-bill") tx else JsonObject(tx + mapOf(
                        "status" to JsonPrimitive(if (id == "purchase") "POSTED" else "PENDING"),
                        "creditCardMetadata" to JsonNull,
                        "currencyCode" to JsonPrimitive(if (foreign && id == "parking") "USD" else "BRL")
                    ))
                }
                ApiResponse(200, JsonObject(data + ("results" to JsonArray(rows))).toString())
            }
        }
        return BillingService(config, PluggyClient(config, transport))
    }

    @Test fun `preview includes paginated unlinked pending purchases and refunds without inventing a bill`() {
        val report = service().openBill(BILLING_DEMO_CARD, StatementPeriod.parse("dateFrom=2026-10-01&dateTo=2026-10-31"))
        assertEquals(JsonNull, report["bill"])
        assertEquals(2, report["previewTransactions"]!!.jsonArray.size)
        assertEquals(15.0, report["previewTotal"]!!.jsonPrimitive.double)
        assertEquals(1, report["unclassifiedTransactionCount"]!!.jsonPrimitive.int)
        assertFalse(report.containsKey("exportTotal"))
        assertThrows(AppException::class.java) { service().openBill("another-card") }
    }

    @Test fun `missing conversion keeps preview total unavailable`() {
        val report = service(true).openBill(BILLING_DEMO_CARD, StatementPeriod.parse("dateFrom=2026-10-01&dateTo=2026-10-31"))
        assertEquals(JsonNull, report["previewTotal"])
        assertTrue(report["previewTransactions"]!!.jsonArray.any { it.jsonObject["conversionMissing"]!!.jsonPrimitive.boolean })
    }

    @Test fun `closed bills are not included in the open preview`() {
        val service = ConnectionRegistry.demo().service("demo-1")
        val card = service.cards().single()["id"]!!.jsonPrimitive.content
        assertTrue(service.openBill(card)["transactions"]!!.jsonArray.isEmpty())
    }

    @Test fun `estimated and custom cycles exclude future installments and respect inclusive boundaries`() {
        fun fixture(closing: String? = null): BillingService {
            val config = Config("fake", "fake", BILLING_DEMO_ITEM)
            val transport = HttpTransport { req ->
                when(req.uri.path) {
                    "/bills" -> ApiResponse(200, """{"page":1,"totalPages":1,"results":[{"id":"bill","dueDate":"2026-11-05","billClosingDate":${closing?.let { "\"$it\"" } ?: "null"},"totalAmount":10,"totalAmountCurrencyCode":"BRL"}]}""")
                    "/v2/transactions" -> {
                        val rows = listOf("2026-10-29", "2026-10-31", "2026-11-26", "2026-11-30", "2026-12-27").mapIndexed { i, day ->
                            """{"id":"tx-$i","accountId":"$BILLING_DEMO_CARD","date":"$day","amount":10,"currencyCode":"BRL","description":"Parcela","status":"PENDING","type":"DEBIT","creditCardMetadata":null}"""
                        }
                        ApiResponse(200, """{"results":[${rows.joinToString(",")}],"next":null}""")
                    }
                    else -> BillingDemoTransport().send(req)
                }
            }
            return BillingService(config, PluggyClient(config, transport)) { java.time.Instant.parse("2026-11-13T12:00:00Z") }
        }
        val automatic = fixture().openBill(BILLING_DEMO_CARD)
        assertEquals(3, automatic["previewTransactions"]!!.jsonArray.size)
        assertEquals(30, automatic["previewTotal"]!!.jsonPrimitive.int)
        assertEquals("2026-10-31", automatic["period"]!!.jsonObject["dateFrom"]!!.jsonPrimitive.content)
        assertEquals(2, automatic["excludedOutsidePeriodCount"]!!.jsonPrimitive.int)
        val closing = fixture("2026-10-28").openBill(BILLING_DEMO_CARD)
        assertEquals("2026-11-28", closing["period"]!!.jsonObject["dateTo"]!!.jsonPrimitive.content)
        assertEquals(3, closing["previewTransactions"]!!.jsonArray.size)
        val custom = fixture().openBill(BILLING_DEMO_CARD, StatementPeriod.parse("dateFrom=2026-10-29&dateTo=2026-11-26"))
        assertEquals(3, custom["previewTransactions"]!!.jsonArray.size)
        assertEquals("USER", custom["period"]!!.jsonObject["source"]!!.jsonPrimitive.content)
        assertThrows(AppException::class.java) { StatementPeriod.parse("dateFrom=2026-11-30&dateTo=2026-10-01") }
    }

    @Test fun `preview workbook exports pending rows within period with typed cells and notice`() {
        val period = StatementPeriod.parse("dateFrom=2026-10-28&dateTo=2026-10-30")
        val bytes = ExcelExport.createPreview(service().openBill(BILLING_DEMO_CARD, period))
        org.apache.poi.xssf.usermodel.XSSFWorkbook(java.io.ByteArrayInputStream(bytes)).use { workbook ->
            val sheet = workbook.getSheet("Prévia")
            assertEquals(2, sheet.lastRowNum)
            assertEquals(listOf("Item", "Descrição", "Data", "Valor", "Cor"), (0..4).map { sheet.getRow(0).getCell(it).stringCellValue })
            assertEquals(25.0, sheet.getRow(1).getCell(3).numericCellValue)
            assertEquals(-10.0, sheet.getRow(2).getCell(3).numericCellValue)
            assertTrue(sheet.getRow(0).getCell(3).cellComment.string.string.contains("NÃO É FATURA FECHADA"))
            assertTrue(sheet.getRow(0).getCell(3).cellComment.string.string.contains("2026-10-28 a 2026-10-30"))
        }
        assertThrows(AppException::class.java) { ExcelExport.createPreview(service(true).openBill(BILLING_DEMO_CARD, period)) }
        LocalApi(service(), 0).use { api ->
            api.start()
            val client = java.net.http.HttpClient.newHttpClient()
            fun get(card: String) = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI("http://127.0.0.1:${api.port}/api/v1/connections/default/cards/$card/open-bill/export?dateFrom=2026-10-28&dateTo=2026-10-30")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray())
            val response = get(BILLING_DEMO_CARD)
            assertEquals(200, response.statusCode())
            assertTrue(response.headers().firstValue("Content-Disposition").orElse("").contains("previa-"))
            assertEquals(404, get("foreign-card").statusCode())
        }
    }
}
