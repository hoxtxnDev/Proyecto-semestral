package cl.duoc.teqgastos.data.remote.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Proveedor desacoplado de credenciales JWT de sesión para inyección automática vía [AuthInterceptor].
 */
interface SessionTokenProvider {
    val hasActiveToken: StateFlow<Boolean>
    fun getAccessToken(): String?
    fun saveAccessToken(token: String)
    fun clearToken()
}

/**
 * Implementación thread-safe en memoria del proveedor de token JWT.
 */
class InMemorySessionTokenProvider : SessionTokenProvider {

    @Volatile
    private var accessToken: String? = null

    private val _hasActiveToken = MutableStateFlow(false)
    override val hasActiveToken: StateFlow<Boolean> = _hasActiveToken.asStateFlow()

    override fun getAccessToken(): String? = accessToken

    override fun saveAccessToken(token: String) {
        val limpio = token.trim()
        accessToken = limpio.ifEmpty { null }
        _hasActiveToken.value = accessToken != null
    }

    override fun clearToken() {
        accessToken = null
        _hasActiveToken.value = false
    }
}
