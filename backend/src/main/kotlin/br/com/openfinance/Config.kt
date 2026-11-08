package br.com.openfinance

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

// Não usar data class: toString() e copy() não devem expor as credenciais.
class Config(val clientId: String, val clientSecret: String, val itemId: String, val allowRealData: Boolean = false) {
    override fun toString(): String = "Config([REDACTED])"

    companion object {
        fun load(environment: Map<String, String> = System.getenv(), file: Path = Path.of(".env"), itemIdOverride: String? = null): Config {
            val values = if (file.exists()) {
                try {
                    parseEnv(Files.readString(file))
                } catch (error: AppException) {
                    throw error
                } catch (_: Exception) {
                    throw AppException("ENV_READ_ERROR", "Não foi possível ler o arquivo .env local.")
                }
            } else {
                emptyMap()
            }
            return from((values + environment).let { if (itemIdOverride == null) it else it + ("PLUGGY_ITEM_ID" to itemIdOverride) })
        }

        fun from(values: Map<String, String>): Config {
            fun required(key: String): String = values[key]?.trim()
                ?.takeIf { it.isNotEmpty() && !it.startsWith("YOUR_") }
                ?: throw AppException("CONFIG_REQUIRED", "Preencha $key no .env local (consulte .env.example).")

            val allowRealData = values["PLUGGY_ALLOW_REAL_DATA"]?.trim()?.toBooleanStrictOrNull()
                ?: if (values["PLUGGY_ALLOW_REAL_DATA"].isNullOrBlank()) false else
                    throw AppException("INVALID_CONFIG", "PLUGGY_ALLOW_REAL_DATA deve ser true ou false.")
            val config = Config(required("PLUGGY_CLIENT_ID"), required("PLUGGY_CLIENT_SECRET"), required("PLUGGY_ITEM_ID"), allowRealData)
            if (!Regex("^[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$").matches(config.itemId)) {
                throw AppException("INVALID_ITEM_ID", "PLUGGY_ITEM_ID deve ser o UUID do item conectado.")
            }
            return config
        }

        internal fun parseEnv(content: String): Map<String, String> = buildMap {
            content.removePrefix("\uFEFF").lineSequence().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith('#')) return@forEach
                val separator = line.indexOf('=')
                if (separator < 1) invalidEnv()
                val key = line.substring(0, separator).trim()
                if (!Regex("[A-Za-z_][A-Za-z0-9_]*").matches(key)) invalidEnv()
                val value = line.substring(separator + 1).trim()
                val decoded = if (value.startsWith('"') || value.startsWith('\'')) {
                    val closing = value.indexOf(value[0], startIndex = 1)
                    if (closing < 0) invalidEnv()
                    val suffix = value.substring(closing + 1).trim()
                    if (suffix.isNotEmpty() && !suffix.startsWith('#')) invalidEnv()
                    value.substring(1, closing)
                } else {
                    value.substringBefore('#').trimEnd()
                }
                put(key, decoded)
            }
        }

        private fun invalidEnv(): Nothing = throw AppException(
            "INVALID_ENV", "Formato inválido no .env. Use CHAVE=valor, uma variável por linha.",
        )
    }
}
