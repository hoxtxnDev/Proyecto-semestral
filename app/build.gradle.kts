import java.util.Properties
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    jacoco
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val customApiBaseUrl = (localProps.getProperty("TEQGASTOS_API_BASE_URL") ?: "").trim()
val resolvedTeqGastosBaseUrl = when {
    customApiBaseUrl.isBlank() -> "https://api.teqmed.cl/v1/"
    customApiBaseUrl.endsWith("/") -> customApiBaseUrl
    else -> "$customApiBaseUrl/"
}
val defaultUseMockBackend = customApiBaseUrl.isBlank()

android {
    namespace = "cl.duoc.teqgastos"
    compileSdk = 35

    defaultConfig {
        applicationId = "cl.duoc.teqgastos"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // URLs base de APIs externas reales y backend REST corporativo TEQMED SPA (Spring Boot / ngrok / Mock)
        buildConfigField("String", "MINDICADOR_BASE_URL", "\"https://mindicador.cl/\"")
        buildConfigField("String", "NOMINATIM_BASE_URL", "\"https://nominatim.openstreetmap.org/\"")
        buildConfigField("String", "TEQGASTOS_API_BASE_URL", "\"$resolvedTeqGastosBaseUrl\"")
        buildConfigField("Boolean", "DEFAULT_USE_MOCK_BACKEND", "$defaultUseMockBackend")
    }

    // Configuración de firma digital de producción leyendo keystore.properties local o variables de entorno
    val ksFile = file(keystoreProps.getProperty("storeFile", "keystore/teqgastos-release.jks"))
    val ksStorePassword = keystoreProps.getProperty("storePassword") ?: System.getenv("TEQGASTOS_KEYSTORE_PASSWORD")
    val ksKeyAlias = keystoreProps.getProperty("keyAlias") ?: System.getenv("TEQGASTOS_KEY_ALIAS")
    val ksKeyPassword = keystoreProps.getProperty("keyPassword") ?: System.getenv("TEQGASTOS_KEY_PASSWORD")
    val hasReleaseSigning = ksFile.exists() &&
        !ksStorePassword.isNullOrBlank() &&
        !ksKeyAlias.isNullOrBlank() &&
        !ksKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = ksFile
                storePassword = ksStorePassword
                keyAlias = ksKeyAlias
                keyPassword = ksKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.all {
            it.configure<JacocoTaskExtension> {
                isIncludeNoLocationClasses = true
                excludes = listOf("jdk.internal.*")
            }
        }
    }
}

// Reporte JaCoCo de cobertura lógica (Dominio, Red, Mappers, Repositorio y ViewModels)
tasks.register<JacocoReport>("jacocoLogicTestReport") {
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val logicIncludes = listOf(
        "cl/duoc/teqgastos/domain/**",
        "cl/duoc/teqgastos/data/remote/core/ApiConfig*",
        "cl/duoc/teqgastos/data/remote/core/ApiRuntime*",
        "cl/duoc/teqgastos/data/remote/core/ApiResult*",
        "cl/duoc/teqgastos/data/remote/core/SafeApiCall*",
        "cl/duoc/teqgastos/data/remote/core/AuthInterceptor*",
        "cl/duoc/teqgastos/data/remote/core/UserAgentInterceptor*",
        "cl/duoc/teqgastos/data/remote/core/InMemorySessionTokenProvider*",
        "cl/duoc/teqgastos/data/remote/core/StaticNetworkMonitor*",
        "cl/duoc/teqgastos/data/remote/core/RetrofitClientFactory*",
        "cl/duoc/teqgastos/data/remote/datasource/**",
        "cl/duoc/teqgastos/data/remote/mapper/**",
        "cl/duoc/teqgastos/data/remote/mock/**",
        "cl/duoc/teqgastos/data/repository/**",
        "cl/duoc/teqgastos/ui/screens/**/*ViewModel.class",
        "cl/duoc/teqgastos/ui/screens/**/*UiState.class"
    )

    val kotlinClasses = fileTree("${layout.buildDirectory.get()}/tmp/kotlin-classes/debug") {
        include(logicIncludes)
        exclude("**/*\$Companion*", "**/*\$WhenMappings*", "**/*Factory*")
    }

    classDirectories.setFrom(files(kotlinClasses))
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory.get()) {
            include("jacoco/testDebugUnitTest.exec", "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
        }
    )
}

dependencies {
    // Core Android & Lifecycle (MVVM + StateFlow)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose & Material Design 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Navigation Compose
    implementation(libs.androidx.navigation.compose)

    // Persistencia Local: Room Database con KSP
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Geolocalización: Google Play Services Location
    implementation(libs.play.services.location)

    // Coroutines para operaciones asíncronas y GPS
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // Capa de Red y Consumo de APIs REST (Retrofit 2 + OkHttp 4 + Kotlinx Serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)

    // Testing Unitario (JUnit 4 + MockK + Coroutines Test + OkHttp MockWebServer)
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
