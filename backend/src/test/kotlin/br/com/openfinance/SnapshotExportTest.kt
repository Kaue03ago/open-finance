package br.com.openfinance
import br.com.openfinance.api.*
import br.com.openfinance.pluggy.*
import kotlinx.serialization.json.*
import java.net.URI
import java.net.http.*
import java.io.ByteArrayInputStream
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class SnapshotExportTest {
    @Test fun `closed invoice export preserves confirmed rows from every page of displayed report`() {
        var calls = 0
        var providerChanged = false
        val config = Config("fake", "fake", BILLING_DEMO_ITEM)
        val service = BillingService(config, PluggyClient(config, HttpTransport { req ->
            calls++
            if (req.uri.path != "/v2/transactions") BillingDemoTransport().send(req) else {
                val secondPage = req.uri.rawQuery.contains("after=")
                val days = if (providerChanged) emptyList() else if (secondPage) listOf(18,19,21,23,27,28,29) else listOf(11,15,26)
                val rows = days.map { day ->
                    """{"id":"tx-$day","accountId":"$BILLING_DEMO_CARD","date":"2026-11-$day","description":"Compra $day","amount":10,"currencyCode":"BRL","type":"DEBIT","status":"POSTED","creditCardMetadata":{"billId":"$BILLING_DEMO_BILL"}}"""
                }
                val next = if (secondPage || providerChanged) "null" else "\"?accountId=$BILLING_DEMO_CARD&after=page2\""
                ApiResponse(200, """{"results":[${rows.joinToString(",")}],"next":$next}""")
            }
        }))
        LocalApi(service, 0).use { api ->
            api.start()
            val client = HttpClient.newHttpClient()
            fun get(path: String) = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).GET().build(), HttpResponse.BodyHandlers.ofByteArray())
            val response = get("/api/v1/bills/$BILLING_DEMO_BILL")
            assertEquals(200, response.statusCode())
            val report = Json.parseToJsonElement(response.body().toString(Charsets.UTF_8)).jsonObject
            val expected = report.getValue("exportTransactions").jsonArray
            assertEquals(10, expected.size)
            val beforeDownload = calls
            providerChanged = true
            val download = get("/api/v1/exports/${report.getValue("exportId").jsonPrimitive.content}")
            assertEquals(200, download.statusCode())
            assertEquals(beforeDownload, calls)
            XSSFWorkbook(ByteArrayInputStream(download.body())).use { workbook ->
                val sheet = workbook.getSheet("Fatura")
                assertEquals(expected.size, sheet.lastRowNum)
                expected.forEachIndexed { index, tx ->
                    assertEquals(tx.jsonObject.getValue("item").jsonPrimitive.content, sheet.getRow(index+1).getCell(0).stringCellValue)
                    assertEquals(tx.jsonObject.getValue("date").jsonPrimitive.content, sheet.getRow(index+1).getCell(2).localDateTimeCellValue.toLocalDate().toString())
                }
            }
        }
    }
    @Test fun `export preserves all displayed late month rows without reading provider again`() {
        var calls=0
        val config=Config("fake","fake",BILLING_DEMO_ITEM)
        val service=BillingService(config,PluggyClient(config,HttpTransport { req ->
            calls++
            if(req.uri.path!="/v2/transactions") BillingDemoTransport().send(req) else {
                val rows=listOf("2026-11-15","2026-11-26","2026-11-27","2026-11-28","2026-11-29").mapIndexed { i, day ->
                    """{"id":"tx-$i","accountId":"$BILLING_DEMO_CARD","date":"$day","description":"Compra $i","amount":10,"currencyCode":"BRL","type":"DEBIT","status":"PENDING","creditCardMetadata":null}"""
                }
                ApiResponse(200,"""{"results":[${rows.joinToString(",")}],"next":null}""")
            }
        }))
        LocalApi(service,0).use { api ->
            api.start();val client=HttpClient.newHttpClient()
            fun get(path:String)=client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:${api.port}$path")).GET().build(),HttpResponse.BodyHandlers.ofByteArray())
            val response=get("/api/v1/cards/$BILLING_DEMO_CARD/open-bill?dateFrom=2026-11-01&dateTo=2026-11-30")
            assertEquals(200,response.statusCode())
            val body=Json.parseToJsonElement(response.body().toString(Charsets.UTF_8)).jsonObject
            val count=calls
            val download=get("/api/v1/exports/${body.getValue("exportId").jsonPrimitive.content}")
            assertEquals(200,download.statusCode());assertEquals(count,calls)
            XSSFWorkbook(ByteArrayInputStream(download.body())).use { workbook ->
                val sheet=workbook.getSheet("Prévia")
                assertEquals(5,sheet.lastRowNum)
                assertEquals(29,sheet.getRow(5).getCell(2).localDateTimeCellValue.dayOfMonth)
            }
            assertEquals(410,get("/api/v1/exports/unknown").statusCode())
        }
    }
}
