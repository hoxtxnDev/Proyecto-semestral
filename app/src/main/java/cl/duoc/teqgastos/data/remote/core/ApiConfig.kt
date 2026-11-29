package cl.duoc.teqgastos.data.remote.core

import cl.duoc.teqgastos.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Constantes globales de red para las APIs integradas en TeqGastos.
 */
object ApiConfig {
    val MINDICADOR_BASE_URL: String = BuildConfig.MINDICADOR_BASE_URL
    val NOMINATIM_BASE_URL: String = BuildConfig.NOMINATIM_BASE_URL
    val TEQGASTOS_API_BASE_URL: String = BuildConfig.TEQGASTOS_API_BASE_URL

    /** URL directa del emulador Android hacia el API Gateway Spring Boot local (:8080). */
    const val SPRING_BOOT_EMULATOR_URL = "http://10.0.2.2:8080/api/v1/"

    const val USER_AGENT = "TeqGastos-Android/1.0 (contacto@teqmed.cl; TEQMED SPA)"
    const val CLIENT_APP_HEADER = "TeqGastos-Android"
    const val ACCEPT_LANGUAGE = "es-CL,es;q=0.9"

    const val CONNECT_TIMEOUT_SECONDS = 10L
    const val READ_TIMEOUT_SECONDS = 15L
    const val WRITE_TIMEOUT_SECONDS = 15L

    /** Vigencia de caché local de tasas UF/USD (6 horas) antes de sugerir refresco automático. */
    const val INDICADORES_CACHE_TTL_MILLIS = 6L * 60L * 60L * 1000L

    /** Determina si la URL configurada corresponde a un túnel ngrok activo. */
    fun isNgrokUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.contains(".ngrok-free.app") ||
            lower.contains(".ngrok-free.dev") ||
            lower.contains(".ngrok.io") ||
            lower.contains(".ngrok.app")
    }
}

/**
 * Configuración editable en tiempo de ejecución desde la pestaña Ajustes.
 * Permite alternar entre el interceptor Mock local (demostración 100% funcional sin servidor externo)
 * y un servidor REST corporativo real o expuesto mediante túnel **ngrok**
 * (ej. `https://xxxx-xx-xx.ngrok-free.app/api/v1/`).
 */
data class ApiRuntimeSettings(
    val useMockBackend: Boolean = BuildConfig.DEFAULT_USE_MOCK_BACKEND,
    val backendBaseUrl: String = ApiConfig.TEQGASTOS_API_BASE_URL
) {
    val isNgrokUrl: Boolean
        get() = ApiConfig.isNgrokUrl(backendBaseUrl)
}

object ApiRuntimeConfig {
    private val _settings = MutableStateFlow(ApiRuntimeSettings())
    val settings: StateFlow<ApiRuntimeSettings> = _settings.asStateFlow()

    val useMockBackend: Boolean
        get() = _settings.value.useMockBackend

    val backendBaseUrl: String
        get() = _settings.value.backendBaseUrl

    fun setUseMockBackend(enabled: Boolean) {
        _settings.update { it.copy(useMockBackend = enabled) }
    }

    fun setBackendBaseUrl(url: String): Boolean {
        val normalizada = normalizarUrlBase(url) ?: return false
        _settings.update { it.copy(backendBaseUrl = normalizada) }
        return true
    }

    /**
     * Configura una URL de túnel ngrok (o servidor REST externo) y opcionalmente desactiva el modo Mock
     * para enrutar de inmediato todos los ViewModels hacia el backend remoto.
     */
    fun configureBackendEndpoint(url: String, disableMockOnSuccess: Boolean = true): Boolean {
        val normalizada = normalizarUrlBase(url) ?: return false
        _settings.update {
            it.copy(
                backendBaseUrl = normalizada,
                useMockBackend = if (disableMockOnSuccess) false else it.useMockBackend
            )
        }
        return true
    }

    fun resetDefaults() {
        _settings.value = ApiRuntimeSettings()
    }

    fun normalizarUrlBase(url: String): String? {
        val limpia = url.trim()
        if (limpia.isEmpty()) return null
        val lower = limpia.lowercase()
        val conEsquema = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> limpia
            lower.contains(".ngrok") -> "https://$limpia"
            lower.startsWith("localhost:") ||
                lower.startsWith("localhost/") ||
                lower.startsWith("127.0.0.1:") ||
                lower.startsWith("10.0.2.2:") -> "http://$limpia"
            else -> return null
        }
        return if (conEsquema.endsWith("/")) conEsquema else "$conEsquema/"
    }
}
