package cl.duoc.teqgastos.data.remote.api

import cl.duoc.teqgastos.data.remote.dto.MindicadorResponseDto
import retrofit2.http.GET

/**
 * Contrato Retrofit para la API pública chilena `mindicador.cl`.
 * Provee las tasas oficiales diarias de **UF** y **Dólar Observado (USD)** en CLP.
 */
interface MindicadorApiService {

    @GET("api")
    suspend fun obtenerIndicadoresHoy(): MindicadorResponseDto
}
