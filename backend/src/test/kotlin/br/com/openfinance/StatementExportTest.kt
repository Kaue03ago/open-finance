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
    @Test fun `individual and consolidated routes export two colored tables with positive values and preserve origin`() {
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
                    val count = if(index == 0) 1 else 2
                    assertEquals("Entradas", sheet.getRow(0).getCell(0).stringCellValue)
                    assertEquals("Saídas", sheet.getRow(0).getCell(6).stringCellValue)
                    for (offset in listOf(0,6)) {
                        assertEquals(listOf("Item", "Descrição", "Data", "Valor", "Cor"), (0..4).map { sheet.getRow(1).getCell(offset+it).stringCellValue })
                        val values = (2 until 2+count).map { sheet.getRow(it).getCell(offset+3).numericCellValue }
                        assertTrue(values.all { it >= 0 })
                        assertEquals(if(offset == 6) count*25.0 else if(index == 0) 1000.0 else 3000.0, values.sum())
                        val rgb=sheet.getRow(2).getCell(offset+3).cellStyle.fillForegroundXSSFColor.rgb.joinToString("") { "%02X".format(it.toInt() and 255) }
                        assertEquals(if(offset==0) "6FA8DC" else "F4CCCC",rgb)
                        assertEquals(2026,sheet.getRow(2).getCell(offset+2).localDateTimeCellValue.year)
                    }
                    if(index==1) assertTrue(sheet.getRow(2).getCell(1).stringCellValue.contains("Banco"))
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
