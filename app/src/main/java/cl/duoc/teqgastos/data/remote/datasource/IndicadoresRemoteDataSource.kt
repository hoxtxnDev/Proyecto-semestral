package cl.duoc.teqgastos.data.remote.datasource

import cl.duoc.teqgastos.data.remote.api.MindicadorApiService
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.map
import cl.duoc.teqgastos.data.remote.core.safeApiCall
import cl.duoc.teqgastos.data.remote.mapper.IndicadoresMapper
import cl.duoc.teqgastos.domain.model.TasasCambio

/**
 * Fuente de datos remota para consultar indicadores económicos reales de Chile (`mindicador.cl`).
 */
class IndicadoresRemoteDataSource(
    private val apiService: MindicadorApiService
) {
    suspend fun obtenerTasasCambioEnVivo(): ApiResult<TasasCambio> {
        return safeApiCall(source = "mindicador.cl", maxRetries = 1) {
            apiService.obtenerIndicadoresHoy()
        }.map { dto ->
            IndicadoresMapper.fromDto(dto)
        }
    }
}
