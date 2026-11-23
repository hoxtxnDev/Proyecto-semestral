package cl.duoc.teqgastos.data.remote.core

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor OkHttp para APIs públicas externas (`mindicador.cl` y `OpenStreetMap Nominatim`).
 * Inyecta un `User-Agent` identificable (requisito obligatorio de la política de uso de Nominatim)
 * y preferencia de idioma español de Chile (`es-CL`).
 */
class UserAgentInterceptor(
    private val userAgent: String = ApiConfig.USER_AGENT,
    private val acceptLanguage: String = ApiConfig.ACCEPT_LANGUAGE
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .header("Accept-Language", acceptLanguage)
            .build()
        return chain.proceed(request)
    }
}
