package cl.duoc.teqgastos.data.remote.datasource

import cl.duoc.teqgastos.data.remote.api.TeqGastosApiService
import cl.duoc.teqgastos.data.remote.core.ApiResult
import cl.duoc.teqgastos.data.remote.core.safeApiCall
import cl.duoc.teqgastos.data.remote.dto.ActualizarEstadoRequestDto
import cl.duoc.teqgastos.data.remote.dto.ActualizarRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.ApiHealthDto
import cl.duoc.teqgastos.data.remote.dto.CatalogosFormularioDto
import cl.duoc.teqgastos.data.remote.dto.CrearRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportRequestDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportResponseDto
import cl.duoc.teqgastos.data.remote.dto.GastoDto
import cl.duoc.teqgastos.data.remote.dto.LoginRequestDto
import cl.duoc.teqgastos.data.remote.dto.LoginResponseDto
import cl.duoc.teqgastos.data.remote.dto.OpcionCatalogoDto
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.dto.TeqRutaTrasladoDto
import cl.duoc.teqgastos.data.remote.dto.UsuarioDto

/**
 * Fuente de datos remota que envuelve todos los endpoints de [TeqGastosApiService]
 * (ya sea apuntando a un túnel **ngrok**, servidor corporativo o `TeqGastosMockInterceptor`).
 */
class TeqGastosRemoteDataSource(
    private val apiService: TeqGastosApiService
) {
    suspend fun checkHealth(): ApiResult<ApiHealthDto> =
        safeApiCall(source = "TeqGastos API", maxRetries = 0) {
            apiService.checkHealth()
        }

    suspend fun obtenerCatalogos(): ApiResult<CatalogosFormularioDto> =
        safeApiCall(source = "TeqGastos Catalogos API", maxRetries = 1) {
            apiService.obtenerCatalogos()
        }

    suspend fun crearOpcionCatalogo(request: OpcionCatalogoDto): ApiResult<OpcionCatalogoDto> =
        safeApiCall(source = "TeqGastos Catalogos API", maxRetries = 0) {
            apiService.crearOpcionCatalogo(request)
        }

    suspend fun obtenerUsuarios(): ApiResult<List<UsuarioDto>> =
        safeApiCall(source = "TeqGastos Auth API", maxRetries = 1) {
            apiService.obtenerUsuarios()
        }

    suspend fun login(email: String, password: String): ApiResult<LoginResponseDto> =
        safeApiCall(source = "TeqGastos Auth API", maxRetries = 0) {
            apiService.login(LoginRequestDto(email = email, password = password))
        }

    suspend fun obtenerRendiciones(rol: String? = null, estado: String? = null): ApiResult<List<RendicionDto>> =
        safeApiCall(source = "TeqGastos API", maxRetries = 1) {
            apiService.obtenerRendiciones(rol = rol, estado = estado)
        }

    suspend fun crearRendicion(request: CrearRendicionRequestDto): ApiResult<RendicionDto> =
        safeApiCall(source = "TeqGastos API", maxRetries = 1) {
            apiService.crearRendicion(request)
        }

    suspend fun actualizarRendicion(
        rendicionId: Int,
        centroCosto: String,
        medioPago: String,
        estado: String? = null,
        comentarioRevision: String? = null
    ): ApiResult<RendicionDto> =
        safeApiCall(source = "TeqGastos API", maxRetries = 1) {
            apiService.actualizarRendicion(
                rendicionId = rendicionId,
                request = ActualizarRendicionRequestDto(
                    centroCosto = centroCosto,
                    medioPago = medioPago,
                    estado = estado,
                    comentarioRevision = comentarioRevision
                )
            )
        }

    suspend fun eliminarRendicion(rendicionId: Int): ApiResult<Unit> =
        safeApiCall(source = "TeqGastos API", maxRetries = 0) {
            apiService.eliminarRendicion(rendicionId = rendicionId)
            Unit
        }

    suspend fun registrarGasto(rendicionId: Int, gasto: GastoDto): ApiResult<GastoDto> =
        safeApiCall(source = "TeqGastos API", maxRetries = 1) {
            apiService.registrarGasto(rendicionId = rendicionId, gasto = gasto)
        }

    suspend fun actualizarEstadoRendicion(
        rendicionId: Int,
        nuevoEstado: String,
        comentarioRevision: String? = null,
        codigoPagoFinanzas: String? = null
    ): ApiResult<RendicionDto> =
        safeApiCall(source = "TeqGastos API", maxRetries = 1) {
            apiService.actualizarEstadoRendicion(
                rendicionId = rendicionId,
                request = ActualizarEstadoRequestDto(
                    nuevoEstado = nuevoEstado,
                    comentarioRevision = comentarioRevision,
                    codigoPagoFinanzas = codigoPagoFinanzas
                )
            )
        }

    suspend fun eliminarGasto(rendicionId: Int, gastoId: Int): ApiResult<Unit> =
        safeApiCall(source = "TeqGastos API", maxRetries = 0) {
            apiService.eliminarGasto(rendicionId = rendicionId, gastoId = gastoId)
            Unit
        }

    suspend fun obtenerUltimoTrasladoTeqRuta(tecnicoId: Int): ApiResult<TeqRutaTrasladoDto> =
        safeApiCall(source = "TeqRuta API", maxRetries = 1) {
            apiService.obtenerUltimoTrasladoTeqRuta(tecnicoId = tecnicoId)
        }

    suspend fun exportarLoteErp(request: ErpExportRequestDto): ApiResult<ErpExportResponseDto> =
        safeApiCall(source = "ERP API", maxRetries = 1) {
            apiService.exportarLoteErp(request)
        }
}
