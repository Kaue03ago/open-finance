package br.com.openfinance

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class CliTest {
    @TempDir
    lateinit var directory: Path

    private fun process(vararg args: String): Process {
        val java = Path.of(System.getProperty("java.home"), "bin", if (System.getProperty("os.name").startsWith("Windows")) "java.exe" else "java").toString()
        return ProcessBuilder(java, "-cp", System.getProperty("app.test.classpath"), "br.com.openfinance.MainKt", *args)
            .directory(directory.toFile())
            .apply { environment().keys.removeIf { it.startsWith("PLUGGY_") } }
            .start()
    }

    @Test
    fun `demo subprocess emits UTF-8 JSON exclusively and exits zero`() {
        val child = process("--demo")
        assertTrue(child.waitFor(20, TimeUnit.SECONDS))
        val stdout = child.inputStream.readAllBytes().toString(Charsets.UTF_8)
        val stderr = child.errorStream.readAllBytes().toString(Charsets.UTF_8)
        assertEquals(0, child.exitValue(), stderr)
        assertEquals("", stderr)
        val output = Json.parseToJsonElement(stdout).jsonObject
        assertEquals("offline-fixture", output["source"]!!.jsonPrimitive.content)
        assertEquals(2, output["transactions"]!!.jsonArray.size)
        assertTrue(stdout.contains("Alimentação"))
        assertFalse(stdout.contains("apiKey"))
        assertFalse(stdout.contains("offline-demo-key"))
    }

    @Test
    fun `missing credentials subprocess exits one with safe error and empty stdout`() {
        val child = process()
        assertTrue(child.waitFor(20, TimeUnit.SECONDS))
        assertEquals(1, child.exitValue())
        assertEquals("", child.inputStream.readAllBytes().toString(Charsets.UTF_8))
        val error = Json.parseToJsonElement(child.errorStream.readAllBytes().toString(Charsets.UTF_8)).jsonObject
        assertEquals("CONFIG_REQUIRED", error["error"]!!.jsonObject["code"]!!.jsonPrimitive.content)
    }

    @Test
    fun `help and demo do not require configuration and invalid arguments are safe`() {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        fun run(vararg args: String): Int = runCli(arrayOf(*args), emptyMap(), directory.resolve("missing"), PrintStream(out), PrintStream(err))
        assertEquals(0, run("--help"))
        assertTrue(out.toString().contains("gradlew"))
        out.reset()
        assertEquals(1, run("PRIVATE"))
        assertEquals("", out.toString())
        assertFalse(err.toString().contains("PRIVATE"))
    }
}
