package br.com.openfinance

import br.com.openfinance.domain.Snapshot
import br.com.openfinance.pluggy.JdkHttpTransport
import br.com.openfinance.pluggy.PluggyClient
import br.com.openfinance.pluggy.PluggyProvider
import java.io.PrintStream
import java.nio.file.Path
import kotlin.system.exitProcess
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal val outputJson = Json { prettyPrint = true; encodeDefaults = true }

fun main(args: Array<String>) {
    // JSON com acentos também quando stdout/stderr são redirecionados no Windows..
    val stdout = PrintStream(System.out, true, Charsets.UTF_8)
    val stderr = PrintStream(System.err, true, Charsets.UTF_8)
    exitProcess(runCli(args, stdout = stdout, stderr = stderr))
}

internal fun runCli(
    args: Array<String>,
    environment: Map<String, String> = System.getenv(),
    envFile: Path = Path.of(".env"),
    stdout: PrintStream = System.out,
    stderr: PrintStream = System.err,
): Int = try {
    if (args.size > 1 || (args.size == 1 && args[0] !in setOf("--demo", "--help"))) {
        throw AppException("INVALID_ARGUMENT", "Use gradlew run, gradlew demo ou gradlew run --args=--help.")
    }
    if (args.firstOrNull() == "--help") {
        stdout.println("gradlew run: consulta o sandbox usando .env\ngradlew demo: usa fixtures offline, sem credenciais ou rede")
    } else {
        val demo = args.firstOrNull() == "--demo"
        val config = if (demo) Config("offline", "offline", DEMO_ITEM) else Config.load(environment, envFile)
        val transport = if (demo) DemoTransport() else JdkHttpTransport()
        val extraction = PluggyProvider(PluggyClient(config, transport)).extractSandbox(config.itemId)
        stdout.println(outputJson.encodeToString(Snapshot(
            source = if (demo) "offline-fixture" else "sandbox-api",
            provider = extraction.provider,
            accounts = extraction.accounts,
            transactions = extraction.transactions,
        )))
    }
    0
} catch (error: Exception) {
    val safe = error as? AppException ?: AppException("UNEXPECTED_ERROR", "Falha inesperada. Nenhum detalhe sensível foi registrado.")
    stderr.println(buildJsonObject {
        put("error", buildJsonObject { put("code", safe.code); put("message", safe.message) })
    })
    1
}
