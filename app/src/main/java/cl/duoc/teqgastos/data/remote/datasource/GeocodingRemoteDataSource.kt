package cl.duoc.teqgastos.data.remote.datasource

import cl.duoc.teqgastos.data.remote.api.NominatimApiService
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.map
import cl.duoc.teqgastos.data.remote.core.safeApiCall
import cl.duoc.teqgastos.data.remote.mapper.GeocodingMapper
import cl.duoc.teqgastos.domain.model.UbicacionResuelta

/**
 * Fuente de datos remota para geocodificación inversa de coordenadas GPS mediante OpenStreetMap Nominatim.
 */
class GeocodingRemoteDataSource(
    private val apiService: NominatimApiService
) {
    suspend fun resolverDireccion(latitud: Double, longitud: Double): ApiResult<UbicacionResuelta> {
        return safeApiCall(source = "OpenStreetMap Nominatim", maxRetries = 1) {
            apiService.reverseGeocode(latitud = latitud, longitud = longitud)
        }.map { dto ->
            GeocodingMapper.fromDto(dto, latitudOriginal = latitud, longitudOriginal = longitud)
        }
    }
}
