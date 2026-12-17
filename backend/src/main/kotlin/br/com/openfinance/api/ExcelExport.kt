package br.com.openfinance.api

import br.com.openfinance.AppException
import br.com.openfinance.pluggy.*
import kotlinx.serialization.json.*
import java.time.LocalDate
import java.io.ByteArrayOutputStream
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFWorkbook

object ExcelExport {
    fun create(report: BillReport): ByteArray {
        return write(report.exportTransactions, report.bill["currency"].stringValue(), "Fatura",
            "Total informado: R$ ${report.total}\nTotal exportado: R$ ${report.exportTotal}\nDiferença: R$ ${report.exportDifference}\nConsultado em: ${report.fetchedAt}\n" + report.warnings.joinToString("\n"))
    }

    fun createPreview(report: JsonObject): ByteArray {
        val rows = report["previewTransactions"].arrayValue().map { element ->
            val tx = element.objectValue()
            BillLine(tx["id"].stringValue(), tx["item"].stringValue(), tx.getValue("description").jsonPrimitive.content,
                LocalDate.parse(tx["date"].stringValue()), tx["amount"]?.takeUnless { it == JsonNull }?.decimal(),
                tx["currency"].stringValue(), tx["status"].stringValue())
        }
        val period = report["period"].objectValue()
        return write(rows, report["currency"].stringValue(), "Prévia",
            "PRÉVIA — NÃO É FATURA FECHADA\nPeríodo: ${period["dateFrom"].stringValue()} a ${period["dateTo"].stringValue()}\nSubtotal disponível: ${report["previewTotal"]}\nConsultado em: ${report["fetchedAt"].stringValue()}\n" + report["warnings"].arrayValue().joinToString("\n") { it.stringValue() })
    }

    fun createStatement(report: JsonObject): ByteArray {
        if (report["status"]?.jsonPrimitive?.content in setOf("PARTIAL", "FAILED"))
            throw AppException("INCOMPLETE_STATEMENT", "Consulte novamente os bancos com falha antes de exportar o extrato consolidado.")
        val currencies = report["summaryByCurrency"]?.jsonArray?.map { it.jsonObject.getValue("currency").jsonPrimitive.content }
            ?: listOf(report.getValue("currency").jsonPrimitive.content)
        if (currencies.any { it != "BRL" }) throw AppException("UNSUPPORTED_CURRENCY", "A exportação de extrato exige contas em BRL.")
        val rows = listOf("inflows", "outflows").flatMap { report[it].arrayValue() }.map { it.objectValue() }
        if (rows.size > 100_000) throw AppException("EXPORT_LIMIT", "Limite de 100 mil linhas por exportação.")
        if (rows.any { it["amount"] == null || it["amount"] == JsonNull }) throw AppException("CURRENCY_MISMATCH", "Há lançamento sem conversão para exportar.")
        val incomingIds = report["inflows"].arrayValue().size
        // Preserve direction independently of the numeric sign, including zero-value movements.
        fun lines(field: String) = report[field].arrayValue().map { it.objectValue() }.sortedWith(compareBy({ it["date"].stringValue() }, { it["id"].stringValue() }))
        val period = report["period"].objectValue()
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Extrato")
            val font = workbook.createFont().apply { color = IndexedColors.BLACK.index }
            fun section(field: String, title: String, offset: Int, hex: String) {
                val color = org.apache.poi.xssf.usermodel.XSSFColor(java.awt.Color.decode(hex), org.apache.poi.xssf.usermodel.DefaultIndexedColorMap())
                fun style(format: String? = null, bold: Boolean = false) = workbook.createCellStyle().apply {
                    setFillForegroundColor(color); fillPattern = org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND
                    setFont(if (bold) workbook.createFont().apply { this.bold = true; this.color = IndexedColors.BLACK.index } else font)
                    if (format != null) dataFormat = workbook.createDataFormat().getFormat(format)
                }
                val regular = style(); val heading = style(bold = true)
                val dates = style("dd/mm/yyyy"); val amounts = style("#,##0.00")
                fun row(index: Int) = sheet.getRow(index) ?: sheet.createRow(index)
                row(0).createCell(offset).apply { setCellValue(title); cellStyle = heading }
                listOf("Item", "Descrição", "Data", "Valor", "Cor").forEachIndexed { col, label -> row(1).createCell(offset+col).apply { setCellValue(label); cellStyle = heading } }
                lines(field).forEachIndexed { index, tx ->
                    val r = row(index+2)
                    for (col in 0..4) r.createCell(offset+col).cellStyle = regular
                    r.getCell(offset).setCellValue(tx["description"].stringValue())
                    val origin = if (tx.containsKey("connectionName")) "${tx["connectionName"].stringValue()} / ${tx["accountName"].stringValue()} (${tx["accountId"].stringValue()})" else report["account"].objectValue()["name"].stringValue()
                    r.getCell(offset+1).setCellValue(origin)
                    r.getCell(offset+2).apply { setCellValue(LocalDate.parse(tx["date"].stringValue()).atStartOfDay()); cellStyle = dates }
                    r.getCell(offset+3).apply { setCellValue(tx["amount"].decimal().abs().toDouble()); cellStyle = amounts }
                    r.getCell(offset+4).setBlank()
                }
                listOf(42,40,15,18,12).forEachIndexed { col, width -> sheet.setColumnWidth(offset+col,width*256) }
                val helper=workbook.creationHelper
                val comment=sheet.createDrawingPatriarch().createCellComment(helper.createClientAnchor().apply { col1=offset.toShort(); col2=(offset+5).toShort(); row1=0; row2=8 })
                comment.author="OpenFinance"
                comment.string=helper.createRichTextString("$title — valores positivos. Período: ${period["dateFrom"]} a ${period["dateTo"]}. Somente confirmados. Entradas: $incomingIds. Consultado em: ${report["fetchedAt"]}.\n"+report["warnings"].arrayValue().joinToString("\n") { it.stringValue() })
                row(0).getCell(offset).cellComment=comment
            }
            section("inflows", "Entradas", 0, "#6FA8DC")
            section("outflows", "Saídas", 6, "#F4CCCC")
            sheet.setColumnWidth(5,3*256); sheet.createFreezePane(0,2)
            return ByteArrayOutputStream().use { out -> workbook.write(out); out.toByteArray() }
        }
    }

    private fun write(rows: List<BillLine>, currency: String, title: String, note: String): ByteArray {
        if (currency != "BRL") throw AppException("UNSUPPORTED_CURRENCY", "Esta exportação está configurada para BRL.")
        if (rows.size > 100_000) throw AppException("EXPORT_LIMIT", "Limite de 100 mil linhas por exportação.")
        if (rows.any { it.amount == null }) throw AppException("CURRENCY_MISMATCH", "Exportação bloqueada: há lançamento sem valor convertido para a moeda do cartão.")
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet(title)
            val headerStyle = workbook.createCellStyle().apply {
                setFont(workbook.createFont().apply { bold = true; color = IndexedColors.DARK_BLUE.index })
            }
            val dateStyle = workbook.createCellStyle().apply { dataFormat = workbook.createDataFormat().getFormat("dd/mm/yyyy") }
            val moneyStyle = workbook.createCellStyle().apply { dataFormat = workbook.createDataFormat().getFormat("\"R$\" #,##0.00;[Red]-\"R$\" #,##0.00") }
            val header = sheet.createRow(0)
            listOf("Item", "Descrição", "Data", "Valor", "Cor").forEachIndexed { col, title ->
                header.createCell(col).apply { setCellValue(title); cellStyle = headerStyle }
            }
            rows.forEachIndexed { index, tx ->
                val row = sheet.createRow(index + 1)
                // String cells prevent descriptions beginning with '=' from becoming formulas.
                row.createCell(0).setCellValue(tx.item)
                row.createCell(1).setCellValue(tx.description)
                row.createCell(2).apply { setCellValue(tx.date.atStartOfDay()); cellStyle = dateStyle }
                row.createCell(3).apply { setCellValue(checkNotNull(tx.amount).toDouble()); cellStyle = moneyStyle }
                row.createCell(4).setBlank()
            }
            listOf(42, 28, 15, 19, 12).forEachIndexed { i, width -> sheet.setColumnWidth(i, width * 256) }
            sheet.createFreezePane(0, 1)
            sheet.setAutoFilter(CellRangeAddress(0, rows.size, 0, 4))
            val helper = workbook.creationHelper
            val comment = sheet.createDrawingPatriarch().createCellComment(helper.createClientAnchor().apply {
                col1 = 3; col2 = 8; row1 = 0; row2 = 8
            })
            comment.author = "OpenFinance"
            comment.string = helper.createRichTextString(note)
            header.getCell(3).cellComment = comment
            return ByteArrayOutputStream().use { out -> workbook.write(out); out.toByteArray() }
        }
    }
}
