package cl.duoc.teqgastos.data.remote.core

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/**
 * Ejecuta de forma segura una llamada de red `suspend`, mapeando errores HTTP, de red y
 * serialización a [ApiResult] y aplicando reintentos con backoff exponencial solo ante fallos transitorios.
 *
 * Respeta la concurrencia estructurada relanzando siempre [CancellationException].
 */
suspend fun <T> safeApiCall(
    source: String = "API",
    maxRetries: Int = 1,
    initialDelayMillis: Long = 350L,
    block: suspend () -> T
): ApiResult<T> {
    var intento = 0
    var esperaActual = initialDelayMillis

    while (true) {
        try {
            val data = block()
            return ApiResult.Success(data = data, fromCache = false, source = source)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (httpEx: HttpException) {
            val code = httpEx.code()
            val errorBody = try {
                httpEx.response()?.errorBody()?.string()?.take(300)
            } catch (_: Exception) {
                null
            }
            val esTransitorio = code == 408 || code == 429 || code in 500..599
            if (esTransitorio && intento < maxRetries) {
                intento++
                delay(esperaActual)
                esperaActual *= 2
                continue
            }
            return ApiResult.Error.HttpError(
                code = code,
                message = mapearMensajeHttp(code, source),
                errorBody = errorBody
            )
        } catch (timeoutEx: SocketTimeoutException) {
            if (intento < maxRetries) {
                intento++
                delay(esperaActual)
                esperaActual *= 2
                continue
            }
            return ApiResult.Error.NetworkError(
                message = "Tiempo de espera agotado al conectar con $source. Operando en modo offline.",
                cause = timeoutEx
            )
        } catch (hostEx: UnknownHostException) {
            return ApiResult.Error.NetworkError(
                message = "Sin conexión a internet o host no disponible ($source). Usando respaldo local.",
                cause = hostEx
            )
        } catch (ioEx: IOException) {
            if (intento < maxRetries) {
                intento++
                delay(esperaActual)
                esperaActual *= 2
                continue
            }
            return ApiResult.Error.NetworkError(
                message = "Error de red al comunicarse con $source: ${ioEx.localizedMessage ?: "sin conectividad"}",
                cause = ioEx
            )
        } catch (serEx: SerializationException) {
            return ApiResult.Error.SerializationError(
                message = "Respuesta JSON inesperada desde $source: ${serEx.localizedMessage ?: "formato inválido"}",
                cause = serEx
            )
        } catch (ex: Exception) {
            return ApiResult.Error.UnknownError(
                message = "Error inesperado al consultar $source: ${ex.localizedMessage ?: "desconocido"}",
                cause = ex
            )
        }
    }
}

private fun mapearMensajeHttp(code: Int, source: String): String = when (code) {
    400 -> "Solicitud inválida enviada a $source (HTTP 400)."
    401 -> "Sesión no autorizada o credenciales inválidas en $source (HTTP 401)."
    403 -> "No tienes permisos para acceder a este recurso en $source (HTTP 403)."
    404 -> "Recurso no encontrado en $source (HTTP 404)."
    408 -> "Tiempo de espera agotado en servidor $source (HTTP 408)."
    409 -> "Conflicto de datos en $source (HTTP 409)."
    429 -> "Demasiadas solicitudes a $source. Intenta nuevamente en unos segundos (HTTP 429)."
    in 500..599 -> "Servicio $source temporalmente no disponible (HTTP $code)."
    else -> "Error HTTP $code al consultar $source."
}
