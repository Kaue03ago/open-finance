package br.com.openfinance

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ConfigTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `env file supports BOM CRLF comments quotes and equals inside values`() {
        val path = directory.resolve(".env")
        Files.writeString(path, "\uFEFF# comment\r\nPLUGGY_CLIENT_ID=file-client\r\nPLUGGY_CLIENT_SECRET=\"secret=abc#123\" # comment\r\nPLUGGY_ITEM_ID='$DEMO_ITEM'\r\n")
        val config = Config.load(mapOf("PLUGGY_CLIENT_ID" to "environment-client"), path)
        assertEquals("environment-client", config.clientId)
        assertEquals("secret=abc#123", config.clientSecret)
        assertEquals(DEMO_ITEM, config.itemId)
        assertFalse(config.toString().contains("secret=abc"))
    }

    @Test
    fun `no env file is needed when environment is complete`() {
        val config = Config.load(mapOf("PLUGGY_CLIENT_ID" to "client", "PLUGGY_CLIENT_SECRET" to "secret", "PLUGGY_ITEM_ID" to DEMO_ITEM), directory.resolve("missing"))
        assertEquals(DEMO_ITEM, config.itemId)
    }

    @Test
    fun `missing values and invalid id fail without printing values`() {
        assertEquals("CONFIG_REQUIRED", assertThrows(AppException::class.java) { Config.from(emptyMap()) }.code)
        val error = assertThrows(AppException::class.java) {
            Config.from(mapOf("PLUGGY_CLIENT_ID" to "client", "PLUGGY_CLIENT_SECRET" to "secret", "PLUGGY_ITEM_ID" to "PRIVATE"))
        }
        assertEquals("INVALID_ITEM_ID", error.code)
        assertFalse(error.toString().contains("PRIVATE"))
    }

    @Test
    fun `invalid dotenv fails with no line content`() {
        listOf("PRIVATE", "SECRET=\"PRIVATE", "SECRET=\"PRIVATE\"extra").forEach { line ->
            val error = assertThrows(AppException::class.java) { Config.parseEnv(line) }
            assertEquals("INVALID_ENV", error.code)
            assertFalse(error.toString().contains("PRIVATE"))
        }
    }
}
