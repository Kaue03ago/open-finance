package br.com.openfinance.api

import br.com.openfinance.AppException
import br.com.openfinance.Config
import br.com.openfinance.invalidResponse
import br.com.openfinance.pluggy.*
import java.math.BigDecimal
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.json.*

data class BillLine(val id: String, val item: String, val description: String, val date: LocalDate,
    val amount: BigDecimal?, val currency: String, val status: String,
    val operationType: String? = null, val paymentIdentification: String? = null,
    val originalAmount: BigDecimal? = amount, val originalCurrency: String = currency) {
    val isBillPayment: Boolean get() = paymentIdentification != null
    fun json(): JsonObject = buildJsonObject {
        put("id", id); put("item", item); put("description", description); put("date", date.toString())
        put("amount", amount); put("currency", currency); put("status", status); put("color", "")
        put("operationType", operationType); put("isBillPayment", isBillPayment)
        put("paymentIdentification", paymentIdentification)
        put("originalAmount", originalAmount); put("originalCurrency", originalCurrency)
        put("conversionMissing", amount == null)
    }
}

data class BillReport(val card: JsonObject, val bill: JsonObject, val transactions: List<BillLine>,
    val unlinkedCount: Int, val fetchedAt: Instant) {
    val total: BigDecimal = bill["totalAmount"].decimal()
    val transactionTotal: BigDecimal? = sumAmounts(transactions)
    val difference: BigDecimal? = transactionTotal?.let { total - it }
    // Keep the complete source view for auditing; the spreadsheet contains posted spending/refunds only.
    val exportTransactions: List<BillLine> = transactions.filter { !it.isBillPayment && it.status == "POSTED" }
    val exportTotal: BigDecimal? = sumAmounts(exportTransactions)
    val exportDifference: BigDecimal? = exportTotal?.let { total - it }
    val excludedPaymentCount: Int = transactions.count { it.isBillPayment }
    val excludedUnpostedCount: Int = transactions.count { !it.isBillPayment && it.status != "POSTED" }
    val warnings: List<String> = buildList {
        if (transactions.any { it.amount == null }) add("Há lançamentos sem conversão para a moeda da fatura; totais afetados ficam indisponíveis. A exportação exige conversão de todos os lançamentos exportáveis.")
        if (exportDifference != null && exportDifference.compareTo(BigDecimal.ZERO) != 0) add("O total dos lançamentos exportáveis difere do total informado da fatura. Confira a fatura selecionada, encargos, saldos anteriores e a cobertura dos dados no banco.")
        if (unlinkedCount > 0) add("Há $unlinkedCount transações do cartão sem vínculo de fatura; não foram atribuídas por data.")
        if (excludedPaymentCount > 0) add("$excludedPaymentCount pagamento(s) de fatura excluído(s) da planilha; permanecem em transactions para conferência.")
        if (excludedUnpostedCount > 0) add("$excludedUnpostedCount lançamento(s) pendente(s) ou de estado não informado excluído(s) da planilha.")
        if (transactions.any { it.paymentIdentification == "DESCRIPTION" }) add("Pagamento identificado por descrição exata e direção CREDIT, sem classificação específica do provedor; confira isBillPayment no relatório.")
    }
    fun json(): JsonObject = buildJsonObject {
        put("card", card); put("bill", bill); put("fetchedAt", fetchedAt.toString())
        put("transactions", JsonArray(transactions.map { it.json() }))
        put("transactionTotal", transactionTotal); put("difference", difference)
        put("exportTransactions", JsonArray(exportTransactions.map { it.json() }))
        put("exportTotal", exportTotal); put("exportDifference", exportDifference)
        put("excludedPaymentCount", excludedPaymentCount); put("excludedUnpostedCount", excludedUnpostedCount)
        put("unlinkedTransactionCount", unlinkedCount)
        put("warnings", JsonArray(warnings.map(::JsonPrimitive)))
    }
}

// Sem persistência: cada consulta lê o estado disponível na Pluggy, sem forçar sincronização bancária.
class BillingService(private val config: Config, private val client: PluggyClient,
    private val now: () -> Instant = Instant::now) {
    private fun availableAccounts(): List<JsonObject> {
        val item = client.get("/items/${config.itemId}").objectValue()
        if (item["id"].stringValue() != config.itemId) invalidResponse()
        val sandbox = item["connector"].objectValue()["isSandbox"]
        if (sandbox !in listOf(JsonPrimitive(true), JsonPrimitive(false))) invalidResponse()
        if (sandbox == JsonPrimitive(false) && !config.allowRealData)
            throw AppException("REAL_DATA_DISABLED", "Para consultar seu item real, defina PLUGGY_ALLOW_REAL_DATA=true no .env.")
        item["consentExpiresAt"].optionalString()?.let {
            val expires = try { Instant.parse(it) } catch (_: Exception) { invalidResponse() }
            if (!expires.isAfter(now())) throw AppException("CONSENT_EXPIRED", "Renove o consentimento no provedor.")
        }
        if (item["status"].stringValue() != "UPDATED" || item["executionStatus"].stringValue() != "SUCCESS")
            throw AppException("ITEM_NOT_READY", "A coleta do item não terminou com sucesso. Verifique a conexão no provedor.")
        return pages("/accounts?itemId=${encode(config.itemId)}").map { account ->
            if (account["itemId"].stringValue() != config.itemId) invalidResponse()
            account
        }
            .map { account -> buildJsonObject {
                put("type", account["type"].stringValue()); put("subtype", account["subtype"].optionalString())
                put("id", account["id"].stringValue()); put("name", account["name"].stringValue())
                put("currency", account["currencyCode"].stringValue()); put("balance", account["balance"].decimal())
            } }
    }

    fun cards(): List<JsonObject> = availableAccounts().filter { it["type"].stringValue() == "CREDIT" && it["subtype"].optionalString() == "CREDIT_CARD" }

    fun accounts(): List<JsonObject> = availableAccounts().filter { it["type"].stringValue() == "BANK" }

    fun statement(accountId: String, period: StatementPeriod): JsonObject {
        val account = accounts().find { it["id"].stringValue() == accountId }
            ?: throw AppException("NOT_FOUND", "Conta bancária não encontrada no item configurado.")
        return accountStatement(account, transactions(accountId), period, now())
    }

    fun bills(cardId: String): List<JsonObject> {
        val card = cards().find { it["id"].stringValue() == cardId } ?: notFound()
        return billsFor(card)
    }

    private fun billsFor(card: JsonObject): List<JsonObject> {
        val cardId = card["id"].stringValue()
        return pages("/bills?accountId=${encode(cardId)}").map { bill ->
            bill["accountId"].optionalString()?.let { if (it != cardId) invalidResponse() }
            buildJsonObject {
                put("id", bill["id"].stringValue()); put("cardId", cardId)
                put("dueDate", date(bill["dueDate"].stringValue()).toString())
                put("totalAmount", bill["totalAmount"].decimal())
                put("currency", bill["totalAmountCurrencyCode"].stringValue())
                bill["billClosingDate"].optionalString()?.let { put("closingDate", date(it).toString()) }
            }
        }
    }

    fun report(billId: String): BillReport {
        val matches = cards().flatMap { card -> billsFor(card).filter { it["id"].stringValue() == billId }.map { card to it } }
        if (matches.isEmpty()) notFound()
        if (matches.size != 1) invalidResponse()
        val (card, bill) = matches.single()
        val cardId = card["id"].stringValue()
        val all = transactions(cardId)
        val unlinked = all.count { metadata(it)["billId"].optionalString() == null }
        val selected = all.filter { metadata(it)["billId"].optionalString() == billId }
        if (selected.isEmpty() && (bill["totalAmount"].decimal().signum() != 0 || unlinked > 0))
            throw AppException("BILL_LINK_UNAVAILABLE", "A Pluggy não retornou transações vinculadas a esta fatura. Não é seguro montar a fatura apenas pela data.")
        return BillReport(card, bill, billLines(selected, card, bill["currency"].stringValue()), unlinked, now())
    }

    fun openBill(cardId: String, requestedPeriod: StatementPeriod? = null): JsonObject {
        val card = cards().find { it["id"].stringValue() == cardId } ?: notFound()
        val today = now().atZone(java.time.ZoneId.of("America/Sao_Paulo")).toLocalDate()
        val closing = if (requestedPeriod == null) billsFor(card).mapNotNull { it["closingDate"].optionalString()?.let(::date) }
            .filter { !it.isAfter(today) && !it.plusMonths(1).isBefore(today) }.maxOrNull() else null
        val period = requestedPeriod ?: if (closing != null) StatementPeriod(closing.plusDays(1), closing.plusMonths(1))
            else StatementPeriod(today.withDayOfMonth(1).minusDays(1), today.withDayOfMonth(today.lengthOfMonth()))
        val periodSource = if (requestedPeriod != null) "USER" else if (closing != null) "PREVIOUS_CLOSING_ESTIMATE" else "CALENDAR_ESTIMATE"
        val all = transactions(cardId)
        val pending = all.filter { metadata(it)["billId"].optionalString() == null && it["status"].optionalString() == "PENDING" }
        val selected = pending.filter { date(it["date"].stringValue()) in period.from..period.to }
        val lines = billLines(selected, card, card["currency"].stringValue())
        val spending = lines.filter { !it.isBillPayment }
        return buildJsonObject {
            put("card", card); put("bill", JsonNull); put("isOpenPreview", true)
            put("currency", card.getValue("currency")); put("fetchedAt", now().toString())
            put("period", buildJsonObject { put("dateFrom", period.from.toString()); put("dateTo", period.to.toString()); put("source", periodSource) })
            put("excludedOutsidePeriodCount", pending.size - selected.size)
            put("transactions", JsonArray(lines.map { it.json() }))
            put("previewTransactions", JsonArray(spending.map { it.json() }))
            put("previewTotal", sumAmounts(spending))
            put("excludedPaymentCount", lines.count { it.isBillPayment })
            put("unclassifiedTransactionCount", all.count { metadata(it)["billId"].optionalString() == null && it["status"].optionalString() != "PENDING" })
            put("warnings", buildJsonArray {
                add("Filtro inclusivo pela data do lançamento. O período sugerido é estimado; ajuste ao fechamento real do cartão. Não confirma o vínculo das compras com a fatura.")
                add("Prévia: lançamentos PENDING sem billId disponibilizados pelo provedor. Não há confirmação de vínculo com um único vencimento.")
                add("Compras e parcelas podem estar ausentes até o fechamento ou vencimento. O subtotal não é o total oficial da fatura e não usa o saldo do cartão.")
                add("A consulta não força atualização bancária. A planilha exportada é uma prévia, não uma fatura confirmada.")
                if (lines.any { it.amount == null }) add("Há valores sem conversão disponível; o subtotal afetado fica indisponível.")
            })
        }
    }

    private fun billLines(selected: List<JsonObject>, card: JsonObject, billCurrency: String): List<BillLine> = selected.map { tx ->
            val meta = metadata(tx)
            val currency = tx["currencyCode"].stringValue()
            val converted = if (currency == billCurrency) tx["amount"].decimal()
                else if (card["currency"].stringValue() == billCurrency)
                    tx["amountInAccountCurrency"]?.takeUnless { it == JsonNull }?.decimal()
                else null
            val type = tx["type"].stringValue()
            if (type !in setOf("DEBIT", "CREDIT")) invalidResponse()
            val installment = meta["installmentNumber"]?.takeUnless { it == JsonNull }?.integerValue()
            val count = meta["totalInstallments"]?.takeUnless { it == JsonNull }?.integerValue()
            val detail = if (installment != null) "Parcela $installment" + (count?.let { " de $it" } ?: "") else ""
            BillLine(tx["id"].stringValue(), tx["description"].stringValue(), detail,
                date(tx["date"].stringValue()), converted?.abs()?.let { if (type == "CREDIT") -it else it },
                billCurrency, tx["status"].optionalString() ?: "UNKNOWN",
                tx["operationType"].optionalString(), identifyBillPayment(tx), tx["amount"].decimal(), currency)
        }.sortedWith(compareBy({ it.date }, { it.id }))

    private fun pages(path: String): List<JsonObject> {
        val rows = mutableListOf<JsonObject>()
        val ids = mutableSetOf<String>()
        for (page in 1..1000) {
            val data = client.get("$path&page=$page&pageSize=500").objectValue()
            val batch = data["results"].arrayValue().map { it.objectValue() }
            val totalPages = data["totalPages"].integerValue()
            if (data["page"].integerValue() != page || totalPages < 0 ||
                (totalPages == 0 && (page != 1 || batch.isNotEmpty())) || (totalPages > 0 && page > totalPages)) invalidResponse()
            batch.forEach { if (!ids.add(it["id"].stringValue())) invalidResponse() }
            rows.addAll(batch)
            if (page >= totalPages) return rows
        }
        throw AppException("PAGE_LIMIT", "Limite de páginas excedido; nenhum resultado parcial foi emitido.")
    }

    private fun transactions(cardId: String): List<JsonObject> {
        var query = "?accountId=${encode(cardId)}"
        val queries = mutableSetOf<String>()
        val ids = mutableSetOf<String>()
        val rows = mutableListOf<JsonObject>()
        repeat(1000) {
            if (!queries.add(query)) invalidResponse()
            val data = client.get("/v2/transactions$query").objectValue()
            data["results"].arrayValue().forEach {
                val tx = it.objectValue()
                if (tx["accountId"].stringValue() != cardId || !ids.add(tx["id"].stringValue())) invalidResponse()
                rows.add(tx)
            }
            if (data["next"] == JsonNull) return rows
            val next = data["next"].stringValue()
            if (!next.startsWith('?') || '#' in next) invalidResponse()
            val params = try { next.drop(1).split('&').map {
                val parts = it.split('=', limit = 2)
                URLDecoder.decode(parts[0], Charsets.UTF_8) to URLDecoder.decode(parts.getOrElse(1) { "" }, Charsets.UTF_8)
            }.groupBy({ it.first }, { it.second }) } catch (_: IllegalArgumentException) { invalidResponse() }
            if (params["accountId"] != listOf(cardId) || params["after"]?.size != 1 || params["after"]?.single().isNullOrBlank()) invalidResponse()
            query = next
        }
        throw AppException("PAGE_LIMIT", "Limite de páginas excedido; nenhum resultado parcial foi emitido.")
    }
}

private fun identifyBillPayment(tx: JsonObject): String? {
    val operation = tx["operationType"].optionalString()?.trim()?.uppercase(Locale.ROOT)
    if (operation == "PAGAMENTO_FATURA") return "OPERATION_TYPE"
    // PAGAMENTO may be a purchase. ESTORNO/CASHBACK and other explicit types override description guesses.
    if (operation != null && operation != "OUTROS") return null
    if (tx["type"].stringValue() != "CREDIT") return null
    val description = Normalizer.normalize(tx["description"].stringValue(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    return if (description in setOf("PAGAMENTO DE FATURA", "PAGAMENTO DA FATURA", "PAGAMENTO FATURA",
        "PAGTO FATURA", "PGTO FATURA")) "DESCRIPTION" else null
}

private fun metadata(tx: JsonObject): JsonObject = tx["creditCardMetadata"]?.takeUnless { it == JsonNull }?.objectValue() ?: JsonObject(emptyMap())
internal fun JsonElement?.decimal(): BigDecimal = (this as? JsonPrimitive)?.takeUnless { it.isString }
    ?.content?.toBigDecimalOrNull() ?: invalidResponse()
private fun date(value: String): LocalDate = try { LocalDate.parse(value.take(10)) } catch (_: Exception) { invalidResponse() }
private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)
private fun notFound(): Nothing = throw AppException("NOT_FOUND", "Cartão ou fatura não encontrado no item configurado.")

private fun sumAmounts(lines: List<BillLine>): BigDecimal? =
    if (lines.any { it.amount == null }) null else lines.fold(BigDecimal.ZERO) { sum, tx -> sum + checkNotNull(tx.amount) }
