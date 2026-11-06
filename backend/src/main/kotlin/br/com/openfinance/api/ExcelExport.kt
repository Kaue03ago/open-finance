package br.com.openfinance.api

import br.com.openfinance.AppException
import java.io.ByteArrayOutputStream
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFWorkbook

object ExcelExport {
    fun create(report: BillReport): ByteArray {
        if (report.bill["currency"].toString() != "\"BRL\"")
            throw AppException("UNSUPPORTED_CURRENCY", "Esta exportação está configurada para faturas em BRL.")
        if (report.exportTransactions.size > 100_000) throw AppException("EXPORT_LIMIT", "Fatura excede o limite de 100 mil linhas por exportação.")
        if (report.exportTransactions.any { it.amount == null })
            throw AppException("CURRENCY_MISMATCH", "Exportação bloqueada: há lançamento confirmado sem valor convertido para a moeda da fatura. Consulte conversionMissing no JSON.")
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("Fatura")
            val headerStyle = workbook.createCellStyle().apply {
                setFont(workbook.createFont().apply { bold = true; color = IndexedColors.DARK_BLUE.index })
            }
            val dateStyle = workbook.createCellStyle().apply { dataFormat = workbook.createDataFormat().getFormat("dd/mm/yyyy") }
            val moneyStyle = workbook.createCellStyle().apply { dataFormat = workbook.createDataFormat().getFormat("\"R$\" #,##0.00;[Red]-\"R$\" #,##0.00") }
            val header = sheet.createRow(0)
            listOf("Item", "Descrição", "Data", "Valor", "Cor").forEachIndexed { col, title ->
                header.createCell(col).apply { setCellValue(title); cellStyle = headerStyle }
            }
            report.exportTransactions.forEachIndexed { index, tx ->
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
            sheet.setAutoFilter(CellRangeAddress(0, report.exportTransactions.size, 0, 4))
            val helper = workbook.creationHelper
            val comment = sheet.createDrawingPatriarch().createCellComment(helper.createClientAnchor().apply {
                col1 = 3; col2 = 8; row1 = 0; row2 = 8
            })
            comment.author = "OpenFinance"
            comment.string = helper.createRichTextString("Total informado: R$ ${report.total}\nTotal exportado: R$ ${report.exportTotal}\nDiferença: R$ ${report.exportDifference}\nConsultado em: ${report.fetchedAt}\n" + report.warnings.joinToString("\n"))
            header.getCell(3).cellComment = comment
            return ByteArrayOutputStream().use { out -> workbook.write(out); out.toByteArray() }
        }
    }
}
