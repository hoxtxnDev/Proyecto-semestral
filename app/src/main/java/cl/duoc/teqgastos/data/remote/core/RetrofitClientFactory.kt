package cl.duoc.teqgastos.data.remote.core

import cl.duoc.teqgastos.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Fábrica centralizada de clientes OkHttp y Retrofit con Kotlinx Serialization.
 * Aplica buenas prácticas de seguridad:
 * - Redacta la cabecera `Authorization` en logs de depuración.
 * - Activa `HttpLoggingInterceptor` únicamente en builds `DEBUG`.
 * - Configura timeouts acotados y tolerancia a campos desconocidos en respuestas JSON.
 */
object RetrofitClientFactory {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()

    /**
     * Crea un [OkHttpClient] configurado con timeouts, interceptores personalizados y logging seguro.
     */
    fun createOkHttpClient(
        interceptors: List<Interceptor> = emptyList(),
        enableLogging: Boolean = BuildConfig.DEBUG,
        connectTimeoutSeconds: Long = ApiConfig.CONNECT_TIMEOUT_SECONDS,
        readTimeoutSeconds: Long = ApiConfig.READ_TIMEOUT_SECONDS,
        writeTimeoutSeconds: Long = ApiConfig.WRITE_TIMEOUT_SECONDS
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        interceptors.forEach { builder.addInterceptor(it) }

        if (enableLogging) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("Cookie")
            }
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    /**
     * Crea una instancia de [Retrofit] usando [Kotlinx Serialization] como convertidor JSON.
     */
    fun createRetrofit(
        baseUrl: String,
        okHttpClient: OkHttpClient
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
    }

    /**
     * Interceptor que permite cambiar dinámicamente el host/puerto base del backend corporativo
     * desde la pantalla de Ajustes sin recrear el objeto Retrofit.
     */
    fun createDynamicBaseUrlInterceptor(
        baseUrlProvider: () -> String = { ApiRuntimeConfig.backendBaseUrl }
    ): Interceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val targetBaseUrl = baseUrlProvider().toHttpUrlOrNull()
        val defaultBaseUrl = ApiConfig.TEQGASTOS_API_BASE_URL.toHttpUrlOrNull()

        if (targetBaseUrl != null && defaultBaseUrl != null && targetBaseUrl != defaultBaseUrl) {
            val originalUrl = originalRequest.url
            val relativePath = originalUrl.encodedPath.removePrefix(defaultBaseUrl.encodedPath)
            val newPath = targetBaseUrl.encodedPath.trimEnd('/') + "/" + relativePath.trimStart('/')

            val newUrl = originalUrl.newBuilder()
                .scheme(targetBaseUrl.scheme)
                .host(targetBaseUrl.host)
                .port(targetBaseUrl.port)
                .encodedPath(newPath)
                .build()

            val updatedRequest = originalRequest.newBuilder()
                .url(newUrl)
                .build()
            chain.proceed(updatedRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }
}
