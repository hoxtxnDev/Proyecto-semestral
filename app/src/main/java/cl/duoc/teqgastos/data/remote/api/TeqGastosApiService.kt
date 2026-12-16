package cl.duoc.teqgastos.data.remote.api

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
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Contrato REST completo del backend corporativo de **TeqGastos (TEQMED SPA)**.
 * Compatible de forma transparente con:
 * - Túnel **ngrok** hacia backend local (Spring Boot / Ktor / Node / FastAPI)
 * - Servidor corporativo HTTPS (`https://api.teqmed.cl/v1/`)
 * - Interceptor Mock local para demostraciones autónomas sin servidor externo
 */
interface TeqGastosApiService {

    @GET("health")
    suspend fun checkHealth(): ApiHealthDto

    @GET("catalogos")
    suspend fun obtenerCatalogos(): CatalogosFormularioDto

    @POST("catalogos")
    suspend fun crearOpcionCatalogo(
        @Body request: OpcionCatalogoDto
    ): OpcionCatalogoDto

    @GET("auth/usuarios")
    suspend fun obtenerUsuarios(): List<UsuarioDto>

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): LoginResponseDto

    @GET("rendiciones")
    suspend fun obtenerRendiciones(
        @Query("rol") rol: String? = null,
        @Query("estado") estado: String? = null
    ): List<RendicionDto>

    @POST("rendiciones")
    suspend fun crearRendicion(
        @Body request: CrearRendicionRequestDto
    ): RendicionDto

    @PUT("rendiciones/{id}")
    suspend fun actualizarRendicion(
        @Path("id") rendicionId: Int,
        @Body request: ActualizarRendicionRequestDto
    ): RendicionDto

    @DELETE("rendiciones/{id}")
    suspend fun eliminarRendicion(
        @Path("id") rendicionId: Int
    ): Response<Unit>

    @POST("rendiciones/{id}/gastos")
    suspend fun registrarGasto(
        @Path("id") rendicionId: Int,
        @Body gasto: GastoDto
    ): GastoDto

    @PATCH("rendiciones/{id}/estado")
    suspend fun actualizarEstadoRendicion(
        @Path("id") rendicionId: Int,
        @Body request: ActualizarEstadoRequestDto
    ): RendicionDto

    @DELETE("rendiciones/{rendicionId}/gastos/{gastoId}")
    suspend fun eliminarGasto(
        @Path("rendicionId") rendicionId: Int,
        @Path("gastoId") gastoId: Int
    ): Response<Unit>

    @GET("teqruta/traslados/ultimo")
    suspend fun obtenerUltimoTrasladoTeqRuta(
        @Query("tecnicoId") tecnicoId: Int
    ): TeqRutaTrasladoDto

    @POST("finanzas/erp/exportar")
    suspend fun exportarLoteErp(
        @Body request: ErpExportRequestDto
    ): ErpExportResponseDto
}
