package cl.duoc.teqgastos.data.remote.api

import cl.duoc.teqgastos.data.remote.dto.NominatimReverseDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Contrato Retrofit para la API pública de geocodificación inversa de OpenStreetMap (Nominatim).
 * Convierte las coordenadas GPS capturadas en terreno en una dirección real legible.
 */
interface NominatimApiService {

    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") latitud: Double,
        @Query("lon") longitud: Double,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("zoom") zoom: Int = 16
    ): NominatimReverseDto
}
