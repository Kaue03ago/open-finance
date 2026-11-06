package br.com.openfinance

import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlinx.serialization.json.*
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class BillingApiTest {
    private fun service(real: Boolean = false, transform: (ApiRequest, String) -> String = { _, body -> body }): BillingService {
        val config = Config("client", "secret", BILLING_DEMO_ITEM, real)
        val fixture = BillingDemoTransport()
        return BillingService(config, PluggyClient(config, HttpTransport { request ->
            ApiResponse(200, transform(request, fixture.send(request).body))
        }))
    }

    @Test fun `bill report follows cursor filters exact bill and preserves decimal signs`() {
        val report = service().report(BILLING_DEMO_BILL)
        assertEquals(listOf("parking", "purchase", "refund"), report.transactions.map { it.id })
        assertEquals(BigDecimal("115.10"), report.transactionTotal)
        assertEquals(0, checkNotNull(report.difference).signum())
        assertEquals("Parcela 2 de 3", report.transactions[1].description)
        assertEquals(BigDecimal("-10.00"), report.transactions[2].amount)
        assertTrue(report.warnings.isEmpty())
    }

    @Test fun `foreign amounts use provider conversion and preserve refunds and original values`() {
        val report = service { req, body -> if (req.uri.path == "/v2/transactions")
            body.replace("\"currencyCode\":\"BRL\"", "\"currencyCode\":\"USD\",\"amountInAccountCurrency\":50.25") else body }.report(BILLING_DEMO_BILL)
        assertEquals(BigDecimal("50.25"), report.exportTotal)
        assertEquals(BigDecimal("-50.25"), report.transactions.last().amount)
        assertEquals(BigDecimal("10.00"), report.transactions.last().originalAmount)
        XSSFWorkbook(ByteArrayInputStream(ExcelExport.create(report))).use {
            assertEquals(-50.25, it.getSheetAt(0).getRow(3).getCell(3).numericCellValue)
        }
    }

    @Test fun `unknown card and bill cannot escape configured item`() {
        assertEquals("NOT_FOUND", assertThrows(AppException::class.java) { service().bills("unknown") }.code)
        assertEquals("NOT_FOUND", assertThrows(AppException::class.java) { service().report("unknown") }.code)
        val bad = service { req, body -> if (req.uri.path == "/accounts") body.replace("\"itemId\":\"$BILLING_DEMO_ITEM\"", "\"itemId\":\"other\"") else body }
        assertEquals("INVALID_RESPONSE", assertThrows(AppException::class.java) { bad.cards() }.code)
    }

    @Test fun `real data requires opt in and expired consent fails closed`() {
        val replaceSandbox: (ApiRequest, String) -> String = { _, body -> body.replace("\"isSandbox\":true", "\"isSandbox\":false") }
        assertEquals("REAL_DATA_DISABLED", assertThrows(AppException::class.java) { service(transform = replaceSandbox).cards() }.code)
        assertEquals(1, service(real = true, transform = replaceSandbox).cards().size)
        val expired = service(real = true) { req, body ->
            if (req.uri.path.startsWith("/items/")) body.dropLast(1) + ",\"consentExpiresAt\":\"2020-01-01T00:00:00Z\"}" else body
        }
        assertEquals("CONSENT_EXPIRED", assertThrows(AppException::class.java) { expired.cards() }.code)
    }

    @Test fun `missing bill linkage never silently produces calendar month export`() {
        val unlinked = service { req, body -> if (req.uri.path == "/v2/transactions") body.replace("\"billId\":\"$BILLING_DEMO_BILL\"", "\"billId\":null") else body }
        assertEquals("BILL_LINK_UNAVAILABLE", assertThrows(AppException::class.java) { unlinked.report(BILLING_DEMO_BILL) }.code)
    }

    @Test fun `mismatches are exposed without adjusting source values`() {
        val mismatch = service { req, body -> if (req.uri.path == "/bills") body.replace("115.10", "120.10") else body }
        val report = mismatch.report(BILLING_DEMO_BILL)
        assertEquals(BigDecimal("5.00"), report.difference)
        assertEquals(1, report.warnings.size)
        XSSFWorkbook(ByteArrayInputStream(ExcelExport.create(report))).use { book ->
            assertTrue(book.getSheetAt(0).getRow(0).getCell(3).cellComment.string.string.contains("Diferença: R$ 5.00"))
        }
    }

    @Test fun `mixed currency and malicious cursor cannot produce misleading export`() {
        val currency = service { req, body -> if (req.uri.path == "/v2/transactions") body.replace("BRL", "USD") else body }
        val unresolved = currency.report(BILLING_DEMO_BILL)
        assertNull(unresolved.exportTotal)
        assertNull(unresolved.difference)
        assertEquals("USD", unresolved.transactions.first().originalCurrency)
        assertEquals("CURRENCY_MISMATCH", assertThrows(AppException::class.java) { ExcelExport.create(unresolved) }.code)
        val cursor = service { req, body -> if (req.uri.path == "/v2/transactions") body.replace("?accountId=$BILLING_DEMO_CARD&after=page2", "?accountId=other&after=page2") else body }
        assertEquals("INVALID_RESPONSE", assertThrows(AppException::class.java) { cursor.report(BILLING_DEMO_BILL) }.code)
    }

    @Test fun `numbered pagination finds a bill on the second page`() {
        val paged = service { req, body ->
            if (req.uri.path != "/bills") body
            else if (req.uri.rawQuery.contains("page=2")) body.replace("\"page\":1", "\"page\":2").replace("\"totalPages\":1", "\"totalPages\":2")
            else """{"page":1,"totalPages":2,"results":[]}"""
        }
        assertEquals(BILLING_DEMO_BILL, paged.bills(BILLING_DEMO_CARD).single()["id"]!!.jsonPrimitive.content)
        assertEquals(3, paged.report(BILLING_DEMO_BILL).transactions.size)
    }

    @Test fun `repeated pages and duplicate transaction ids fail rather than inflate totals`() {
        val pages = service { req, body -> if (req.uri.path == "/bills") body.replace("\"totalPages\":1", "\"totalPages\":2") else body }
        assertEquals("INVALID_RESPONSE", assertThrows(AppException::class.java) { pages.bills(BILLING_DEMO_CARD) }.code)
        val duplicates = service { req, body -> if (req.uri.path == "/v2/transactions") body.replace("\"id\":\"refund\"", "\"id\":\"parking\"") else body }
        assertEquals("INVALID_RESPONSE", assertThrows(AppException::class.java) { duplicates.report(BILLING_DEMO_BILL) }.code)
    }

    @Test fun `xlsx has exact columns typed dates numeric BRL blank color and no formula injection`() {
        val report = service { _, body -> body.replace("Estacionamento presencial", "=HYPERLINK(1)") }.report(BILLING_DEMO_BILL)
        XSSFWorkbook(ByteArrayInputStream(ExcelExport.create(report))).use { book ->
            val sheet = book.getSheetAt(0)
            assertEquals(listOf("Item", "Descrição", "Data", "Valor", "Cor"), sheet.getRow(0).map { it.stringCellValue })
            assertEquals(3, sheet.lastRowNum)
            assertEquals(CellType.STRING, sheet.getRow(1).getCell(0).cellType)
            assertEquals("=HYPERLINK(1)", sheet.getRow(1).getCell(0).stringCellValue)
            assertEquals(CellType.NUMERIC, sheet.getRow(1).getCell(2).cellType)
            assertEquals("2026-10-28", sheet.getRow(1).getCell(2).localDateTimeCellValue.toLocalDate().toString())
            assertEquals("dd/mm/yyyy", sheet.getRow(1).getCell(2).cellStyle.dataFormatString)
            assertEquals(25.0, sheet.getRow(1).getCell(3).numericCellValue)
            assertEquals(-10.0, sheet.getRow(3).getCell(3).numericCellValue)
            assertEquals(CellType.BLANK, sheet.getRow(1).getCell(4).cellType)
            assertEquals(5, sheet.getRow(1).lastCellNum.toInt())
        }
    }

    @Test fun `HTTP API serves cards bills transactions xlsx and safe errors`() {
        LocalApi(service(), 0).use { api ->
            api.start()
            val client = HttpClient.newHttpClient()
            fun request(path: String, method: String = "GET", origin: String? = null): HttpResponse<ByteArray> {
                val builder = HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).method(method, HttpRequest.BodyPublishers.noBody())
                if (origin != null) builder.header("Origin", origin)
                return client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
            }
            assertEquals(200, request("/health").statusCode())
            val cards = request("/api/v1/cards")
            assertEquals(1, Json.parseToJsonElement(String(cards.body(), Charsets.UTF_8)).jsonArray.size)
            assertEquals(200, request("/api/v1/cards/$BILLING_DEMO_CARD/bills").statusCode())
            val tx = request("/api/v1/bills/$BILLING_DEMO_BILL/transactions")
            assertEquals(3, Json.parseToJsonElement(String(tx.body(), Charsets.UTF_8)).jsonObject["transactions"]!!.jsonArray.size)
            val xlsx = request("/api/v1/bills/$BILLING_DEMO_BILL/export?format=xlsx")
            assertEquals(200, xlsx.statusCode())
            assertTrue(xlsx.headers().firstValue("Content-Disposition").orElseThrow().contains(".xlsx"))
            assertEquals("no-store", xlsx.headers().firstValue("Cache-Control").orElseThrow())
            XSSFWorkbook(ByteArrayInputStream(xlsx.body())).use { assertEquals(3, it.getSheetAt(0).lastRowNum) }
            assertEquals(400, request("/api/v1/bills/$BILLING_DEMO_BILL/export?format=csv").statusCode())
            assertEquals(404, request("/api/v1/bills/unknown").statusCode())
            assertEquals(405, request("/api/v1/cards", "POST").statusCode())
            assertEquals(403, request("/api/v1/cards", origin = "https://external.example").statusCode())
        }
    }

    @Test fun `payment description is excluded from xlsx but remains in audit with independent totals`() {
        val report = service { _, body -> body.replace("Estorno exemplo", "  pagamento   de fatura  ") }.report(BILLING_DEMO_BILL)
        assertEquals(3, report.transactions.size)
        assertEquals(2, report.exportTransactions.size)
        assertEquals(1, report.excludedPaymentCount)
        assertEquals("DESCRIPTION", report.transactions.last().paymentIdentification)
        assertEquals(BigDecimal("115.10"), report.transactionTotal)
        assertEquals(BigDecimal("125.10"), report.exportTotal)
        assertEquals(BigDecimal("-10.00"), report.exportDifference)
        assertEquals(2, report.json()["exportTransactions"]!!.jsonArray.size)
        XSSFWorkbook(ByteArrayInputStream(ExcelExport.create(report))).use { book ->
            val sheet = book.getSheetAt(0)
            assertEquals(2, sheet.lastRowNum)
            assertEquals(listOf("Estacionamento presencial", "Compra parcelada"), (1..2).map { sheet.getRow(it).getCell(0).stringCellValue })
            assertTrue(sheet.getRow(0).getCell(3).cellComment.string.string.contains("Total exportado: R$ 125.10"))
        }
    }

    @Test fun `operation type takes precedence and refunds cashback purchases and fees are retained`() {
        listOf("PAGAMENTO_FATURA", "ESTORNO", "CASHBACK", "PAGAMENTO", "TARIFA", "OUTROS").forEach { operation ->
            val report = service { _, body -> body.replace("\"id\":\"refund\"", "\"id\":\"refund\",\"operationType\":\"$operation\"")
                .replace("Estorno exemplo", "PAGAMENTO DE FATURA") }.report(BILLING_DEMO_BILL)
            assertEquals(operation in setOf("PAGAMENTO_FATURA", "OUTROS"), report.transactions.last().isBillPayment, operation)
        }
        val structured = service { _, body -> body.replace("\"id\":\"refund\"", "\"id\":\"refund\",\"operationType\":\"PAGAMENTO_FATURA\"") }.report(BILLING_DEMO_BILL)
        assertEquals("OPERATION_TYPE", structured.transactions.last().paymentIdentification)
        assertEquals(2, structured.exportTransactions.size)
        val normal = service().report(BILLING_DEMO_BILL)
        assertEquals(BigDecimal("-10.00"), normal.exportTransactions.last().amount)
        assertEquals(0, normal.excludedPaymentCount)
    }

    @Test fun `description fallback requires exact payment wording and credit direction`() {
        listOf("ESTORNO PAGAMENTO DE FATURA", "PAGAMENTO", "PAGAMENTO RECEBIDO", "CASHBACK", "LOJA FATURA").forEach { description ->
            val report = service { _, body -> body.replace("Estorno exemplo", description) }.report(BILLING_DEMO_BILL)
            assertEquals(0, report.excludedPaymentCount, description)
        }
        val debit = service { _, body -> body.replace("Compra parcelada", "PAGAMENTO DE FATURA") }.report(BILLING_DEMO_BILL)
        assertEquals(0, debit.excludedPaymentCount)
    }

    @Test fun `only posted nonpayment transactions are exported including empty export`() {
        listOf("PENDING", "UNKNOWN").forEach { status ->
            val report = service { _, body -> body.replace("\"status\":\"POSTED\"", "\"status\":\"$status\"") }.report(BILLING_DEMO_BILL)
            assertEquals(3, report.transactions.size)
            assertEquals(3, report.excludedUnpostedCount)
            assertTrue(report.exportTransactions.isEmpty())
            assertEquals(0, checkNotNull(report.exportTotal).signum())
            XSSFWorkbook(ByteArrayInputStream(ExcelExport.create(report))).use { book ->
                assertEquals(0, book.getSheetAt(0).lastRowNum)
            }
        }
    }

    @Test fun `download headers and workbook both reflect payment exclusion`() {
        val paymentService = service { _, body -> body.replace("Estorno exemplo", "PAGAMENTO DE FATURA") }
        LocalApi(paymentService, 0).use { api ->
            api.start()
            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}/api/v1/bills/$BILLING_DEMO_BILL/export?format=xlsx")).GET().build()
            val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray())
            assertEquals(200, response.statusCode())
            assertEquals("125.10", response.headers().firstValue("X-Export-Total").orElseThrow())
            assertEquals("-10.00", response.headers().firstValue("X-Reconciliation-Difference").orElseThrow())
            assertEquals("1", response.headers().firstValue("X-Excluded-Payment-Count").orElseThrow())
            XSSFWorkbook(ByteArrayInputStream(response.body())).use { assertEquals(2, it.getSheetAt(0).lastRowNum) }
        }
    }
}
