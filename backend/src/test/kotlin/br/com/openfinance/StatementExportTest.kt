package br.com.openfinance

import br.com.openfinance.api.*
import kotlinx.serialization.json.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.http.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class StatementExportTest {
    @Test fun `individual and consolidated routes export signed rows and preserve origin`() {
        val registry = ConnectionRegistry.demo()
        LocalApi(registry, 0).use { api ->
            api.start()
            val client = HttpClient.newHttpClient()
            fun get(path: String) = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
            val account = registry.service("demo-1").accounts().single()["id"]!!.jsonPrimitive.content
            val paths = listOf("/api/v1/connections/demo-1/accounts/$account/statement/export?dateFrom=2026-11-01&dateTo=2026-11-30", "/api/v1/statements/export?connectionIds=demo-1,demo-2&dateFrom=2026-11-01&dateTo=2026-11-30")
            paths.forEachIndexed { index, path ->
                val response = get(path)
                assertEquals(200, response.statusCode())
                XSSFWorkbook(ByteArrayInputStream(response.body())).use { workbook ->
                    val sheet = workbook.getSheet("Extrato")
                    assertEquals(if(index == 0) 2 else 4, sheet.lastRowNum)
                    assertEquals(listOf("Item", "Descrição", "Data", "Valor", "Cor"), (0..4).map { sheet.getRow(0).getCell(it).stringCellValue })
                    val values = (1..sheet.lastRowNum).map { sheet.getRow(it).getCell(3).numericCellValue }
                    assertEquals(if(index == 0) 975.0 else 2950.0, values.sum())
                    assertTrue(values.any { it < 0 })
                    if(index == 1) assertTrue(sheet.getRow(1).getCell(1).stringCellValue.contains("Banco"))
                    assertEquals(2026, sheet.getRow(1).getCell(2).localDateTimeCellValue.year)
                }
            }
            assertEquals(400, get("/api/v1/statements/export?connectionIds=demo-1").statusCode())
            assertEquals(404, get("/api/v1/connections/demo-2/accounts/$account/statement/export?dateFrom=2026-11-01&dateTo=2026-11-30").statusCode())
        }
    }

    @Test fun `export rejects partial results missing conversion and foreign currencies`() {
        val report = ConsolidatedStatement(ConnectionRegistry.demo()).report(ConsolidatedQuery.parse("connectionIds=demo-1&dateFrom=2026-11-01&dateTo=2026-11-30"))
        assertEquals("INCOMPLETE_STATEMENT", assertThrows(AppException::class.java) { ExcelExport.createStatement(JsonObject(report + ("status" to JsonPrimitive("PARTIAL")))) }.code)
        val row = report["inflows"]!!.jsonArray.single().jsonObject
        val missing = JsonObject(report + ("inflows" to JsonArray(listOf(JsonObject(row + ("amount" to JsonNull))))))
        assertEquals("CURRENCY_MISMATCH", assertThrows(AppException::class.java) { ExcelExport.createStatement(missing) }.code)
        val foreign = JsonObject(report + ("summaryByCurrency" to JsonArray(listOf(buildJsonObject { put("currency", "USD") }))))
        assertEquals("UNSUPPORTED_CURRENCY", assertThrows(AppException::class.java) { ExcelExport.createStatement(foreign) }.code)
    }
}
