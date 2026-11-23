package cl.duoc.teqgastos.data.remote.core

/**
 * Representación tipada y segura del resultado de una operación contra una API REST.
 * Evita propagar excepciones sin control hacia los ViewModels o la UI.
 */
sealed interface ApiResult<out T> {

    /**
     * Respuesta exitosa con los datos deserializados o recuperados desde caché local.
     */
    data class Success<T>(
        val data: T,
        val fromCache: Boolean = false,
        val source: String = "API"
    ) : ApiResult<T>

    /**
     * Jerarquía de errores tipados para degradación elegante (Offline-First) y feedback claro al usuario.
     */
    sealed interface Error : ApiResult<Nothing> {
        val message: String

        data class HttpError(
            val code: Int,
            override val message: String,
            val errorBody: String? = null
        ) : Error

        data class NetworkError(
            override val message: String,
            val cause: Throwable? = null
        ) : Error

        data class SerializationError(
            override val message: String,
            val cause: Throwable? = null
        ) : Error

        data class UnknownError(
            override val message: String,
            val cause: Throwable? = null
        ) : Error
    }
}

fun <T> ApiResult<T>.getOrNull(): T? = when (this) {
    is ApiResult.Success -> data
    is ApiResult.Error -> null
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(
        data = transform(data),
        fromCache = fromCache,
        source = source
    )
    is ApiResult.Error -> this
}

inline fun <T> ApiResult<T>.onSuccess(action: (ApiResult.Success<T>) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) action(this)
    return this
}

inline fun <T> ApiResult<T>.onError(action: (ApiResult.Error) -> Unit): ApiResult<T> {
    if (this is ApiResult.Error) action(this)
    return this
}
