package br.com.openfinance.api

import br.com.openfinance.AppException
import br.com.openfinance.Config
import br.com.openfinance.pluggy.PluggyClient
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import kotlinx.serialization.json.*

fun main(args: Array<String>) {
    if (args.any { it != "--demo" }) {
        System.err.println("Uso: ./gradlew serve [--args='--demo']")
        return
    }
    val demo = "--demo" in args
    val connections = if (demo) ConnectionRegistry.demo() else ConnectionRegistry.load()
    val server = LocalApi(connections)
    Runtime.getRuntime().addShutdownHook(Thread { server.close() })
    server.start()
    println("API local: http://127.0.0.1:${server.port} (${if (demo) "demonstração offline" else "Pluggy"}). Ctrl+C para encerrar.")
}

class LocalApi(private val connections: ConnectionRegistry, port: Int = 8080) : AutoCloseable {
    constructor(billing: BillingService, port: Int = 8080) : this(ConnectionRegistry.single(billing), port)
    private val exports = object : LinkedHashMap<String, Pair<Long, () -> ByteArray>>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, () -> ByteArray>>): Boolean = size > 32
    }
    private fun snapshot(report: JsonObject, generate: () -> ByteArray): JsonObject {
        val id = java.util.UUID.randomUUID().toString()
        synchronized(exports) {
            val now = System.currentTimeMillis()
            exports.entries.removeIf { now - it.value.first > 900_000 }
            exports[id] = now to generate
        }
        return JsonObject(report + ("exportId" to JsonPrimitive(id)))
    }
    private val executor = Executors.newFixedThreadPool(4)
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 32).apply {
        this.executor = this@LocalApi.executor
        createContext("/") { exchange -> handle(exchange) }
    }
    val port: Int get() = server.address.port
    fun start() = server.start()
    override fun close() { server.stop(0); executor.shutdownNow() }

    private fun handle(exchange: HttpExchange) {
        try {
            exchange.responseHeaders.set("Cache-Control", "no-store")
            exchange.responseHeaders.set("X-Content-Type-Options", "nosniff")
            // Local-only MVP: reject hostile browser origins and DNS rebinding hosts.
            val host = exchange.requestHeaders.getFirst("Host")
            if (host !in setOf("localhost:$port", "127.0.0.1:$port")) {
                error(exchange, 403, "LOCAL_ONLY", "Acesso permitido apenas pelo endereço local."); return
            }
            val origin = exchange.requestHeaders.getFirst("Origin")
            if (origin != null && origin !in setOf("http://localhost:$port", "http://127.0.0.1:$port")) {
                error(exchange, 403, "ORIGIN_DENIED", "Origem não autorizada."); return
            }
            if (exchange.requestHeaders.getFirst("Sec-Fetch-Site") == "cross-site") {
                error(exchange, 403, "ORIGIN_DENIED", "Origem não autorizada."); return
            }
            if (exchange.requestMethod != "GET") {
                exchange.responseHeaders.set("Allow", "GET")
                error(exchange, 405, "METHOD_NOT_ALLOWED", "Esta API oferece somente consultas GET."); return
            }
            val requestedPath = exchange.requestURI.path
            val savedExport = Regex("/api/v1/exports/([A-Za-z0-9-]+)").matchEntire(requestedPath)
            if (savedExport != null) {
                if (exchange.requestURI.rawQuery != null) throw AppException("INVALID_QUERY", "Esta rota não aceita parâmetros.")
                val entry = synchronized(exports) { exports[savedExport.groupValues[1]] }
                if (entry == null || System.currentTimeMillis() - entry.first > 900_000) {
                    error(exchange, 410, "EXPORT_EXPIRED", "A consulta expirou. Atualize a tela antes de baixar o Excel."); return
                }
                val bytes = entry.second()
                exchange.responseHeaders.set("Content-Disposition", "attachment; filename=\"consulta-cartao.xlsx\"")
                send(exchange, 200, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes); return
            }
            if (requestedPath == "/api/v1/cards/unified") {
                json(exchange, UnifiedCards(connections).report(exchange.requestURI.rawQuery)); return
            }
            if (requestedPath in setOf("/api/v1/statements", "/api/v1/statements/export")) {
                val query = ConsolidatedQuery.parse(exchange.requestURI.rawQuery)
                val report = ConsolidatedStatement(connections).report(query)
                if (requestedPath.endsWith("/export")) statementExcel(exchange, report) else json(exchange, report); return
            }
            if (requestedPath == "/api/v1/connections") {
                if (exchange.requestURI.rawQuery != null) {
                    error(exchange, 400, "INVALID_QUERY", "A listagem de conexões não aceita parâmetros."); return
                }
                json(exchange, connections.list()); return
            }
            if (requestedPath == "/health" && exchange.requestURI.rawQuery == null) {
                json(exchange, buildJsonObject { put("status", "UP") }); return
            }
            val scoped = Regex("/api/v1/connections/([a-zA-Z0-9-]+)(/.*)").matchEntire(requestedPath)
            val path = if (scoped == null) requestedPath else "/api/v1" + scoped.groupValues[2]
            val billing by lazy { connections.service(scoped?.groupValues?.get(1)) }
            val openBill = Regex("/api/v1/cards/([A-Za-z0-9-]+)/open-bill(/export)?").matchEntire(path)
            val cardsBills = Regex("/api/v1/cards/([A-Za-z0-9-]+)/bills").matchEntire(path)
            val billRoute = Regex("/api/v1/bills/([A-Za-z0-9-]+)(?:/(transactions|export))?").matchEntire(path)
            val statementRoute = Regex("/api/v1/accounts/([A-Za-z0-9-]+)/statement(/export)?").matchEntire(path)
            val exporting = billRoute?.groupValues?.get(2) == "export"
            val query = exchange.requestURI.rawQuery
            if (statementRoute == null && openBill == null && query != null && !(exporting && query == "format=xlsx")) {
                error(exchange, 400, "INVALID_QUERY", "Esta rota não aceita esses parâmetros. Para exportar use format=xlsx."); return
            }
            when {
                path == "/health" -> json(exchange, buildJsonObject { put("status", "UP") })
                path == "/api/v1/accounts" -> json(exchange, JsonArray(billing.accounts()))
                statementRoute != null -> {
                    val report = billing.statement(statementRoute.groupValues[1], StatementPeriod.parse(query))
                    if (statementRoute.groupValues[2].isNotEmpty()) statementExcel(exchange, report) else json(exchange, report)
                }
                path == "/api/v1/cards" -> json(exchange, JsonArray(billing.cards()))
                openBill != null -> {
                    val report = billing.openBill(openBill.groupValues[1], query?.let { StatementPeriod.parse(it) })
                    if (openBill.groupValues[2].isEmpty()) json(exchange, snapshot(report) { ExcelExport.createPreview(report) }) else {
                        val bytes = ExcelExport.createPreview(report)
                        val period = report.getValue("period").jsonObject
                        val from = period.getValue("dateFrom").jsonPrimitive.content
                        val to = period.getValue("dateTo").jsonPrimitive.content
                        exchange.responseHeaders.set("Content-Disposition", "attachment; filename=\"previa-${openBill.groupValues[1]}-$from-$to.xlsx\"")
                        send(exchange, 200, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes)
                    }
                }
                cardsBills != null -> json(exchange, JsonArray(billing.bills(cardsBills.groupValues[1])))
                billRoute != null -> {
                    val report = billing.report(billRoute.groupValues[1])
                    if (!exporting) json(exchange, snapshot(report.json()) { ExcelExport.create(report) }) else {
                        val bytes = ExcelExport.create(report)
                        val id = billRoute.groupValues[1]
                        exchange.responseHeaders.set("Content-Disposition", "attachment; filename=\"fatura-$id.xlsx\"")
                        exchange.responseHeaders.set("X-Bill-Total", report.total.toPlainString())
                        exchange.responseHeaders.set("X-Export-Total", checkNotNull(report.exportTotal).toPlainString())
                        exchange.responseHeaders.set("X-Reconciliation-Difference", checkNotNull(report.exportDifference).toPlainString())
                        exchange.responseHeaders.set("X-Excluded-Payment-Count", report.excludedPaymentCount.toString())
                        exchange.responseHeaders.set("X-Warning-Count", report.warnings.size.toString())
                        send(exchange, 200, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes)
                    }
                }
                else -> error(exchange, 404, "NOT_FOUND", "Rota não encontrada.")
            }
        } catch (error: AppException) {
            val status = when (error.code) {
                "INVALID_PERIOD", "INVALID_QUERY", "CONNECTION_REQUIRED" -> 400
                "NOT_FOUND" -> 404
                "REAL_DATA_DISABLED" -> 403
                "INCOMPLETE_STATEMENT", "BILL_LINK_UNAVAILABLE", "ITEM_NOT_READY", "CONSENT_EXPIRED", "CURRENCY_MISMATCH" -> 409
                "UNSUPPORTED_CURRENCY", "EXPORT_LIMIT" -> 422
                else -> 502
            }
            error(exchange, status, error.code, error.message)
        } catch (_: Exception) {
            error(exchange, 500, "INTERNAL_ERROR", "Não foi possível concluir a consulta.")
        } finally { exchange.close() }
    }

    private fun statementExcel(exchange: HttpExchange, report: JsonObject) {
        val bytes = ExcelExport.createStatement(report)
        val period = report.getValue("period").jsonObject
        val from = period.getValue("dateFrom").jsonPrimitive.content
        val to = period.getValue("dateTo").jsonPrimitive.content
        exchange.responseHeaders.set("Content-Disposition", "attachment; filename=\"extrato-$from-$to.xlsx\"")
        send(exchange, 200, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes)
    }

    private fun json(exchange: HttpExchange, value: JsonElement) = send(exchange, 200, "application/json; charset=utf-8", value.toString().toByteArray(Charsets.UTF_8))
    private fun error(exchange: HttpExchange, status: Int, code: String, message: String) {
        val value = buildJsonObject { put("code", code); put("message", message) }
        send(exchange, status, "application/json; charset=utf-8", value.toString().toByteArray(Charsets.UTF_8))
    }
    private fun send(exchange: HttpExchange, status: Int, contentType: String, body: ByteArray) {
        exchange.responseHeaders.set("Content-Type", contentType)
        exchange.sendResponseHeaders(status, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }
}
