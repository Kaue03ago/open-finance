package br.com.openfinance

class AppException(val code: String, override val message: String) : RuntimeException(message)

internal fun invalidResponse(): Nothing =
    throw AppException("INVALID_RESPONSE", "Resposta incompatível com o contrato esperado da Pluggy.")
