package br.com.openfinance.domain

import kotlinx.serialization.Serializable

@Serializable
data class Account(
    val externalId: String,
    val name: String,
    val type: String,
    val currency: String,
    val balance: Double,
    val provider: String = "pluggy",
)

@Serializable
data class Transaction(
    val externalId: String,
    val accountExternalId: String,
    val date: String,
    val occurredAt: String,
    val description: String,
    val amount: Double,
    val providerAmount: Double,
    val currency: String,
    val direction: String,
    val category: String?,
    val status: String?,
    val provider: String = "pluggy",
)

@Serializable
data class Snapshot(
    val source: String,
    val provider: String,
    val accounts: List<Account>,
    val transactions: List<Transaction>,
)

data class Extraction(val accounts: List<Account>, val transactions: List<Transaction>, val provider: String = "pluggy")

interface FinanceProvider {
    fun extractSandbox(itemId: String): Extraction
}
