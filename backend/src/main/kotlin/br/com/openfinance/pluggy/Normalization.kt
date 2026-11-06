package br.com.openfinance.pluggy

import br.com.openfinance.domain.Account
import br.com.openfinance.domain.Transaction
import br.com.openfinance.invalidResponse
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlin.math.abs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

internal fun JsonElement?.objectValue(): JsonObject = this as? JsonObject ?: invalidResponse()
internal fun JsonElement?.arrayValue(): JsonArray = this as? JsonArray ?: invalidResponse()
internal fun JsonElement?.stringValue(): String = (this as? JsonPrimitive)
    ?.takeIf { it.isString && it.content.isNotBlank() }?.content ?: invalidResponse()
internal fun JsonElement?.optionalString(): String? = if (this == null || this == JsonNull) null else stringValue()
internal fun JsonElement?.numberValue(): Double = (this as? JsonPrimitive)
    ?.takeUnless { it.isString }?.doubleOrNull?.takeIf { it.isFinite() } ?: invalidResponse()
internal fun JsonElement?.integerValue(): Int = (this as? JsonPrimitive)
    ?.takeUnless { it.isString }?.intOrNull ?: invalidResponse()

internal fun normalizeAccount(value: JsonElement, itemId: String): Account {
    val account = value.objectValue()
    val type = account["type"].stringValue()
    if (account["itemId"].stringValue() != itemId || type !in setOf("BANK", "CREDIT")) invalidResponse()
    return Account(
        externalId = account["id"].stringValue(),
        name = account["name"].stringValue(),
        type = type,
        currency = account["currencyCode"].stringValue(),
        balance = account["balance"].numberValue(),
    )
}

internal fun normalizeTransaction(value: JsonElement, accountId: String): Transaction {
    val tx = value.objectValue()
    val direction = tx["type"].stringValue()
    if (tx["accountId"].stringValue() != accountId || direction !in setOf("DEBIT", "CREDIT")) invalidResponse()
    val occurredAt = tx["date"].stringValue()
    try {
        if (occurredAt.length == 10) LocalDate.parse(occurredAt) else OffsetDateTime.parse(occurredAt)
    } catch (_: DateTimeParseException) {
        invalidResponse()
    }
    val amount = tx["amount"].numberValue()
    val status = tx["status"].optionalString()
    if (status != null && status !in setOf("PENDING", "POSTED")) invalidResponse()
    return Transaction(
        externalId = tx["id"].stringValue(),
        accountExternalId = accountId,
        date = occurredAt.take(10),
        occurredAt = occurredAt,
        description = tx["description"].stringValue(),
        amount = if (amount == 0.0) 0.0 else abs(amount) * if (direction == "DEBIT") -1 else 1,
        providerAmount = amount,
        currency = tx["currencyCode"].stringValue(),
        direction = direction,
        category = tx["category"].optionalString(),
        status = status,
    )
}
