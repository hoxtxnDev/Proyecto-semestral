import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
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

        // URLs base de APIs externas reales y backend REST corporativo TEQMED SPA (soporta túnel ngrok vía local.properties)
        buildConfigField("String", "MINDICADOR_BASE_URL", "\"https://mindicador.cl/\"")
        buildConfigField("String", "NOMINATIM_BASE_URL", "\"https://nominatim.openstreetmap.org/\"")
        buildConfigField("String", "TEQGASTOS_API_BASE_URL", "\"$resolvedTeqGastosBaseUrl\"")
        buildConfigField("Boolean", "DEFAULT_USE_MOCK_BACKEND", "$defaultUseMockBackend")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    // Testing y Herramientas de Debug
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
