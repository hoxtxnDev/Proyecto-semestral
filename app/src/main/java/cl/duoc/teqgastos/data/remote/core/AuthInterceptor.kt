package cl.duoc.teqgastos.data.remote.core

import java.util.UUID
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor OkHttp que añade cabeceras corporativas estándar (`Accept`, `X-Client-App`,
 * `X-Request-Id`), omite la página intersticial de ngrok (`ngrok-skip-browser-warning: true`)
 * e inyecta automáticamente `Authorization: Bearer <JWT>` cuando existe sesión activa.
 */
class AuthInterceptor(
    private val tokenProvider: SessionTokenProvider
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Accept", "application/json")
            .header("X-Client-App", ApiConfig.CLIENT_APP_HEADER)
            .header("X-Request-Id", UUID.randomUUID().toString())
            .header("ngrok-skip-browser-warning", "true")

        val token = tokenProvider.getAccessToken()
        if (!token.isNullOrBlank() && original.header("Authorization") == null) {
            builder.header("Authorization", "Bearer $token")
        }

        return chain.proceed(builder.build())
    }
}
