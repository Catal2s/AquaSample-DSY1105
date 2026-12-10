import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    // JaCoCo: mide la cobertura de las pruebas unitarias
    jacoco
}

// URL del backend. Se cambia en local.properties (backend.url=http://192.168.1.50:8080/).
// Por defecto es el PC visto desde el emulador.
val backendUrl: String = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
    .map { texto -> Properties().apply { load(texto.reader()) }.getProperty("backend.url").orEmpty() }
    .orNull?.trim()?.ifEmpty { null }
    .let { it ?: "http://10.0.2.2:8080/" }
    .let { if (it.endsWith("/")) it else "$it/" }
val backendUri: URI = runCatching { URI(backendUrl) }.getOrElse { throw GradleException("backend.url no es válida: $backendUrl") }
if (backendUri.scheme !in setOf("http", "https") || backendUri.host == null) {
    throw GradleException("backend.url no es válida: $backendUrl (ejemplo: http://192.168.1.50:8080/)")
}

// URL del microservicio de usuarios (login, sesión y cuentas). Se cambia en local.properties
// (usuarios.url=http://192.168.1.50:8081/). Por defecto es el PC visto desde el emulador.
val usuariosUrl: String = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
    .map { texto -> Properties().apply { load(texto.reader()) }.getProperty("usuarios.url").orEmpty() }
    .orNull?.trim()?.ifEmpty { null }
    .let { it ?: "http://10.0.2.2:8081/" }
    .let { if (it.endsWith("/")) it else "$it/" }
val usuariosUri: URI = runCatching { URI(usuariosUrl) }.getOrElse { throw GradleException("usuarios.url no es válida: $usuariosUrl") }
if (usuariosUri.scheme !in setOf("http", "https") || usuariosUri.host == null) {
    throw GradleException("usuarios.url no es válida: $usuariosUrl (ejemplo: http://192.168.1.50:8081/)")
}

// Datos de la firma de la APK release. Viven en keystore.properties (en la raíz, fuera de Git).
// Si el archivo no existe, la app se compila igual (debug) y la release queda sin firmar.
val propiedadesFirma = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}

android {
    namespace = "com.example.aquasample"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.aquasample"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "1.3.0"
        buildConfigField("String", "BACKEND_URL", "\"$backendUrl\"")
        buildConfigField("String", "USUARIOS_URL", "\"$usuariosUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (propiedadesFirma.getProperty("storeFile") != null) {
            create("release") {
                storeFile = rootProject.file(propiedadesFirma.getProperty("storeFile"))
                storePassword = propiedadesFirma.getProperty("storePassword")
                keyAlias = propiedadesFirma.getProperty("keyAlias")
                keyPassword = propiedadesFirma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Registra qué líneas ejecutan las pruebas unitarias (para el reporte de JaCoCo)
            enableUnitTestCoverage = true
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

/**
 * Genera res/xml/network_security_config.xml con los hosts de backend.url y usuarios.url.
 * Android no permite HTTP por defecto y ese archivo no acepta variables ni rangos de IP,
 * así que se escribe al compilar: HTTP queda permitido solo hacia los dos microservicios, en debug y release.
 */
abstract class GenerarConfigRed : DefaultTask() {
    /** Hosts a los que se permite HTTP (sin repetir: normalmente los dos son el mismo PC). */
    @get:Input
    abstract val hosts: SetProperty<String>

    @get:OutputDirectory
    abstract val carpeta: DirectoryProperty

    @TaskAction
    fun generar() {
        val archivo = carpeta.file("xml/network_security_config.xml").get().asFile
        archivo.parentFile.mkdirs()
        archivo.writeText(buildString {
            appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
            appendLine("<network-security-config>")
            appendLine("""    <base-config cleartextTrafficPermitted="false" />""")
            appendLine("""    <domain-config cleartextTrafficPermitted="true">""")
            hosts.get().sorted().forEach { host ->
                appendLine("""        <domain includeSubdomains="false">$host</domain>""")
            }
            appendLine("    </domain-config>")
            append("</network-security-config>")
        })
    }
}

val generarConfigRed = tasks.register<GenerarConfigRed>("generarConfigRed") {
    hosts.set(setOf(backendUri.host, usuariosUri.host))
}

androidComponents {
    onVariants { variante ->
        variante.sources.res?.addGeneratedSourceDirectory(generarConfigRed, GenerarConfigRed::carpeta)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.coil.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.androidx.datastore.preferences)

    // Pruebas unitarias (Guía 15): Kotest + JUnit 5 + MockK + corrutinas
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    // Servidor HTTP falso: prueba que los DTOs calcen con el JSON del contrato (docs/API_USUARIOS.md)
    testImplementation(libs.okhttp.mockwebserver)
    // Permite que las pruebas antiguas de JUnit 4 sigan corriendo junto a JUnit 5
    testRuntimeOnly(libs.junit.vintage.engine)
}

// Obligatorio para usar JUnit 5 (y Kotest) en las pruebas unitarias
tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}


/*
 * Cobertura con JaCoCo. Se mide la lógica evaluable: ViewModels y capa de datos (Repository).
 * Se excluyen las pantallas Compose (se prueban con Compose UI Test), el tema, la navegación
 * y las clases que solo funcionan dentro de Android (Room generado, base de datos y archivos de fotos).
 *
 *   ./gradlew :app:reporteCobertura   → app/build/reports/jacoco/reporteCobertura/html/index.html
 *   ./gradlew :app:verificarCobertura → falla si la cobertura de líneas baja del 90%
 */
val clasesEvaluables = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
    include("com/example/aquasample/viewmodel/**", "com/example/aquasample/data/**")
    exclude(
        "com/example/aquasample/data/FotoStorage*",
        // Dibuja con PdfDocument (solo existe en Android): se prueba en GeneradorPdfTest (androidTest)
        "com/example/aquasample/data/GeneradorPdf*",
        "com/example/aquasample/data/local/AppDatabase*",
        // Migración de Room: necesita SQLite de Android, se prueba en MigracionTest (androidTest)
        "com/example/aquasample/data/local/Migraciones*",
        "**/*_Impl*"
    )
}
val datosDeEjecucion = fileTree(layout.buildDirectory) {
    include("outputs/unit_test_code_coverage/debugUnitTest/*.exec")
}

tasks.register<JacocoReport>("reporteCobertura") {
    group = "verification"
    description = "Ejecuta las pruebas unitarias y genera el reporte de cobertura (HTML y XML)."
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(clasesEvaluables)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(datosDeEjecucion)
    reports {
        html.required = true
        xml.required = true
    }
}

tasks.register<JacocoCoverageVerification>("verificarCobertura") {
    group = "verification"
    description = "Falla si la cobertura de líneas de ViewModel y Repository es menor al 90%."
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(clasesEvaluables)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(datosDeEjecucion)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.90".toBigDecimal()
            }
        }
    }
}
