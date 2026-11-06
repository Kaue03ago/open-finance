plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    application
}

group = "br.com.openfinance"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.apache.poi:poi-ooxml:6.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.register<JavaExec>("serve") {
    group = "application"
    description = "Inicia a API HTTP local de cartões, faturas e exportação XLSX."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("br.com.openfinance.api.ServerKt")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

application {
    mainClass.set("br.com.openfinance.MainKt")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("file.encoding", "UTF-8")
    // Usado no teste da CLI em um processo Java real, sem depender do Gradle no subprocesso.
    systemProperty("app.test.classpath", sourceSets.test.get().runtimeClasspath.asPath)
}

tasks.withType<JavaExec>().configureEach {
    workingDir = projectDir.parentFile // Configuração local permanece na raiz do repositório.
    systemProperty("file.encoding", "UTF-8")
}

tasks.register<JavaExec>("demo") {
    group = "application"
    description = "Emite JSON usando fixtures locais, sem credenciais ou chamadas à Pluggy."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    args("--demo")
}
