package br.com.openfinance.api

import br.com.openfinance.AppException
import br.com.openfinance.Config
import br.com.openfinance.pluggy.*
import java.nio.file.Files
import java.nio.file.Path
import java.net.URI
import kotlinx.serialization.json.*

class BankConnection(val id: String, val name: String, val itemId: String) {
    override fun toString() = "BankConnection([REDACTED])"
}

class ConnectionRegistry(private val entries: List<Pair<BankConnection, BillingService>>) {
    fun list(): JsonArray = JsonArray(entries.map { (connection, _) -> buildJsonObject {
        put("id", connection.id); put("name", connection.name)
    } })

    fun service(id: String?): BillingService {
        if (id == null) {
            if (entries.size == 1) return entries.single().second
            throw AppException("CONNECTION_REQUIRED", "Selecione uma conexão usando /api/v1/connections/{connectionId}/...")
        }
        return entries.find { it.first.id == id }?.second
            ?: throw AppException("NOT_FOUND", "Conexão não cadastrada.")
    }

    companion object {
        fun single(service: BillingService) = ConnectionRegistry(listOf(BankConnection("default", "Minha conexão", "") to service))

        fun parse(content: String): List<BankConnection> {
            try {
                val root = Json.parseToJsonElement(content.removePrefix("\uFEFF")).jsonObject
                require(root.keys == setOf("connections"))
                val rows = root.getValue("connections").jsonArray
                require(rows.isNotEmpty() && rows.size <= 100)
                val result = rows.map { row ->
                    val obj = row.jsonObject
                    require(obj.keys == setOf("id", "name", "itemId"))
                    fun value(key: String): String = obj.getValue(key).jsonPrimitive.let {
                        require(it.isString); it.content.trim().also { text -> require(text.isNotBlank()) }
                    }
                    BankConnection(value("id"), value("name"), value("itemId")).also {
                        require(Regex("[a-zA-Z0-9-]{1,64}").matches(it.id))
                        require(it.name.length <= 100 && it.name.none(Char::isISOControl))
                        require(Regex("[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}").matches(it.itemId))
                    }
                }
                require(result.map { it.id }.distinct().size == result.size)
                require(result.map { it.itemId.lowercase() }.distinct().size == result.size)
                return result
            } catch (_: Exception) {
                throw AppException("INVALID_CONNECTIONS", "Revise connections.local.json: lista não vazia, id e itemId únicos, nome e UUID válidos. Consulte connections.example.json.")
            }
        }

        fun load(file: Path = Path.of("connections.local.json")): ConnectionRegistry {
            if (!Files.exists(file)) {
                val config = Config.load()
                return single(BillingService(config, PluggyClient(config)))
            }
            val definitions = try { parse(Files.readString(file)) } catch (e: AppException) { throw e }
                catch (_: Exception) { throw AppException("CONNECTIONS_READ_ERROR", "Não foi possível ler connections.local.json.") }
            val credentials = Config.load(itemIdOverride = definitions.first().itemId)
            return ConnectionRegistry(definitions.map { definition ->
                val config = Config(credentials.clientId, credentials.clientSecret, definition.itemId, credentials.allowRealData)
                definition to BillingService(config, PluggyClient(config))
            })
        }

        fun demo(): ConnectionRegistry = ConnectionRegistry((1..2).map { index ->
            val item = BILLING_DEMO_ITEM.replace("000010", "0000${index}0")
            val card = BILLING_DEMO_CARD.replace("000011", "0000${index}1")
            val bill = BILLING_DEMO_BILL.replace("000012", "0000${index}2")
            val checking = item.dropLast(1) + "3"
            val config = Config("offline", "offline", item)
            val transport = HttpTransport { request ->
                if (request.uri.path == "/v2/transactions" && request.uri.rawQuery.contains("accountId=$checking")) {
                    return@HttpTransport ApiResponse(200, """{"results":[{"id":"demo-income-$index","accountId":"$checking","description":"Entrada fictícia Banco $index","date":"2026-11-01","type":"CREDIT","amount":${index * 1000},"currencyCode":"BRL","status":"POSTED"},{"id":"demo-expense-$index","accountId":"$checking","description":"Saída fictícia Banco $index","date":"2026-11-02","type":"DEBIT","amount":25,"currencyCode":"BRL","status":"POSTED"}],"next":null}""")
                }
                val original = request.uri.toString().replace(item, BILLING_DEMO_ITEM).replace(card, BILLING_DEMO_CARD).replace(bill, BILLING_DEMO_BILL)
                val response = BillingDemoTransport().send(ApiRequest(URI(original), request.method, request.headers, request.body))
                var body = response.body.replace(BILLING_DEMO_ITEM, item).replace(BILLING_DEMO_CARD, card).replace(BILLING_DEMO_BILL, bill)
                    .replace("Cartão de demonstração", "Cartão do Banco $index")
                if (request.uri.path == "/accounts") {
                    val payload = Json.parseToJsonElement(body).jsonObject
                    val bank = buildJsonObject {
                        put("id", checking); put("itemId", item); put("type", "BANK"); put("subtype", "CHECKING_ACCOUNT")
                        put("name", "Conta do Banco $index"); put("balance", index * 1000 - 25); put("currencyCode", "BRL")
                    }
                    body = JsonObject(payload + ("results" to JsonArray(payload.getValue("results").jsonArray + bank))).toString()
                }
                ApiResponse(response.status, body)
            }
            BankConnection("demo-$index", "Banco $index · demonstração", item) to BillingService(config, PluggyClient(config, transport))
        })
    }
}
