package cl.duoc.teqgastos.data.remote.mock

import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.dto.ActualizarEstadoRequestDto
import cl.duoc.teqgastos.data.remote.dto.ApiErrorResponseDto
import cl.duoc.teqgastos.data.remote.dto.ApiHealthDto
import cl.duoc.teqgastos.data.remote.dto.CrearRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportRequestDto
import cl.duoc.teqgastos.data.remote.dto.ErpExportResponseDto
import cl.duoc.teqgastos.data.remote.dto.GastoDto
import cl.duoc.teqgastos.data.remote.dto.LoginRequestDto
import cl.duoc.teqgastos.data.remote.dto.LoginResponseDto
import cl.duoc.teqgastos.data.remote.dto.RendicionDto
import cl.duoc.teqgastos.data.remote.dto.TeqRutaTrasladoDto
import cl.duoc.teqgastos.data.remote.dto.UsuarioDto
import cl.duoc.teqgastos.utils.NativeResourcesHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.encodeToString
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

/**
 * Interceptor OkHttp de demostración autónoma para el contrato REST de `TeqGastosApiService`.
 *
 * - Cuando `isMockEnabled()` es `true` (por defecto en modo demo), procesa las solicitudes
 *   HTTP a través del pipeline real de Retrofit + OkHttp + AuthInterceptor + Kotlinx Serialization.
 * - Cuando `isMockEnabled()` es `false` (ej. al conectar un túnel **ngrok** o un servidor REST externo
 *   en Ajustes o `local.properties`), delega íntegramente a `chain.proceed(request)` sin interferir.
 */
class TeqGastosMockInterceptor(
    private val isMockEnabled: () -> Boolean = { ApiRuntimeConfig.useMockBackend }
) : Interceptor {

    private val json = RetrofitClientFactory.json
    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()
    private val rendicionSequence = AtomicInteger(100)
    private val gastoSequence = AtomicInteger(500)
    private val rendicionesStore = ConcurrentHashMap<Int, RendicionDto>()

    private val demoUsers = listOf(
        UsuarioDto(
            id = 1,
            nombre = "Carlos Muñoz (Técnico Terreno)",
            email = "tecnico@teqmed.cl",
            rol = UsuarioEntity.ROL_TECNICO,
            centroCostoAutorizado = "CC-MANT-CLINICO-01"
        ),
        UsuarioDto(
            id = 2,
            nombre = "Andrea Soto (Jefatura Técnica)",
            email = "jefatura@teqmed.cl",
            rol = UsuarioEntity.ROL_JEFATURA,
            centroCostoAutorizado = "CC-MANT-CLINICO-01"
        ),
        UsuarioDto(
            id = 3,
            nombre = "Roberto Gómez (Analista Finanzas)",
            email = "finanzas@teqmed.cl",
            rol = UsuarioEntity.ROL_FINANZAS,
            centroCostoAutorizado = "CC-CORPORATIVO-ALL"
        )
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!isMockEnabled()) {
            return chain.proceed(request)
        }

        val path = request.url.encodedPath
        val method = request.method.uppercase(Locale.US)
        val bodyText = readRequestBody(request)

        return when {
            method == "GET" && path.endsWith("/health") -> {
                jsonResponse(
                    request = request,
                    code = 200,
                    payload = json.encodeToString(
                        ApiHealthDto(
                            status = "UP",
                            service = "TeqGastos API (Mock Local Interceptor)",
                            version = "1.0.0",
                            mode = "MOCK_LOCAL",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                )
            }

            method == "POST" && path.endsWith("/auth/login") -> handleLogin(request, bodyText)

            method == "GET" && path.endsWith("/rendiciones") -> {
                val estadoFiltro = request.url.queryParameter("estado")
                val lista = rendicionesStore.values
                    .filter { estadoFiltro.isNullOrBlank() || it.estado.equals(estadoFiltro, ignoreCase = true) }
                    .sortedByDescending { it.fechaCreacion }
                jsonResponse(request, 200, json.encodeToString(lista))
            }

            method == "POST" && path.endsWith("/rendiciones") -> handleCrearRendicion(request, bodyText)

            method == "POST" && path.contains("/rendiciones/") && path.endsWith("/gastos") ->
                handleRegistrarGasto(request, path, bodyText)

            method == "PATCH" && path.contains("/rendiciones/") && path.endsWith("/estado") ->
                handleActualizarEstado(request, path, bodyText)

            method == "DELETE" && path.contains("/rendiciones/") && path.contains("/gastos/") -> {
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(204)
                    .message("No Content")
                    .body("".toResponseBody(jsonMediaType))
                    .build()
            }

            method == "GET" && path.endsWith("/teqruta/traslados/ultimo") -> handleTeqRuta(request)

            method == "POST" && path.endsWith("/finanzas/erp/exportar") -> handleErpExport(request, bodyText)

            else -> jsonResponse(
                request = request,
                code = 404,
                payload = json.encodeToString(
                    ApiErrorResponseDto(
                        error = "NOT_FOUND",
                        message = "Endpoint mock no encontrado: $method $path"
                    )
                )
            )
        }
    }

    private fun handleLogin(request: Request, bodyText: String): Response {
        val loginReq = try {
            json.decodeFromString<LoginRequestDto>(bodyText)
        } catch (_: Exception) {
            return jsonResponse(
                request,
                400,
                json.encodeToString(ApiErrorResponseDto("BAD_REQUEST", "Payload de login inválido"))
            )
        }

        val usuario = demoUsers.find {
            it.email.equals(loginReq.email.trim(), ignoreCase = true)
        }
        return if (usuario != null && loginReq.password == "123456") {
            val tokenDemo = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.teqgastos_${usuario.rol.lowercase()}_${usuario.id}.demo_sig"
            jsonResponse(
                request,
                200,
                json.encodeToString(
                    LoginResponseDto(
                        accessToken = tokenDemo,
                        tokenType = "Bearer",
                        expiresInSeconds = 7200L,
                        usuario = usuario
                    )
                )
            )
        } else {
            jsonResponse(
                request,
                401,
                json.encodeToString(ApiErrorResponseDto("UNAUTHORIZED", "Credenciales corporativas inválidas"))
            )
        }
    }

    private fun handleCrearRendicion(request: Request, bodyText: String): Response {
        val req = json.decodeFromString<CrearRendicionRequestDto>(bodyText)
        val seqId = rendicionSequence.incrementAndGet()
        val creada = RendicionDto(
            id = seqId,
            remoteId = "SRV-REND-$seqId",
            tecnicoId = req.tecnicoId,
            nombreTecnico = req.nombreTecnico,
            centroCosto = req.centroCosto,
            medioPago = req.medioPago,
            fechaCreacion = req.fechaCreacion,
            montoTotalClp = req.montoTotalClp,
            estado = req.estado,
            gastos = req.gastos
        )
        rendicionesStore[seqId] = creada
        return jsonResponse(request, 201, json.encodeToString(creada))
    }

    private fun handleRegistrarGasto(request: Request, path: String, bodyText: String): Response {
        val gastoReq = json.decodeFromString<GastoDto>(bodyText)
        val rendicionId = Regex("/rendiciones/(\\d+)/gastos").find(path)?.groupValues?.get(1)?.toIntOrNull()
            ?: gastoReq.rendicionId
        val creado = gastoReq.copy(
            id = if (gastoReq.id > 0) gastoReq.id else gastoSequence.incrementAndGet(),
            rendicionId = rendicionId
        )
        return jsonResponse(request, 201, json.encodeToString(creado))
    }

    private fun handleActualizarEstado(request: Request, path: String, bodyText: String): Response {
        val req = json.decodeFromString<ActualizarEstadoRequestDto>(bodyText)
        val rendicionId = Regex("/rendiciones/(\\d+)/estado").find(path)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val existente = rendicionesStore[rendicionId] ?: RendicionDto(
            id = rendicionId,
            remoteId = "SRV-REND-$rendicionId",
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz",
            centroCosto = "CC-104 · Operaciones Concepción",
            medioPago = "FONDO_POR_RENDIR",
            fechaCreacion = System.currentTimeMillis(),
            montoTotalClp = 0.0,
            estado = req.nuevoEstado
        )
        val actualizada = existente.copy(
            estado = req.nuevoEstado,
            comentarioRevision = req.comentarioRevision ?: existente.comentarioRevision,
            codigoPagoFinanzas = req.codigoPagoFinanzas ?: existente.codigoPagoFinanzas
        )
        rendicionesStore[rendicionId] = actualizada
        return jsonResponse(request, 200, json.encodeToString(actualizada))
    }

    private fun handleTeqRuta(request: Request): Response {
        val ahora = System.currentTimeMillis()
        val sufijo = (ahora % 10000L).toInt().coerceAtLeast(100)
        val dto = TeqRutaTrasladoDto(
            codigoRuta = "TEQRUTA-BIO-$sufijo",
            origen = "Base TEQMED Concepción",
            destino = "Hospital Las Higueras, Talcahuano",
            distanciaKm = 34.8,
            peajeClp = 4800.0,
            combustibleClp = 22500.0,
            rutPeaje = "76.543.210-K",
            rutCombustible = "99.520.000-7",
            folioPeaje = "80$sufijo",
            folioCombustible = "90$sufijo",
            latitud = NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
            longitud = NativeResourcesHelper.DEFAULT_LON_CONCEPCION,
            direccionGps = "Autopista Concepción - Talcahuano, Biobío",
            timestampMillis = ahora
        )
        return jsonResponse(request, 200, json.encodeToString(dto))
    }

    private fun handleErpExport(request: Request, bodyText: String): Response {
        val req = json.decodeFromString<ErpExportRequestDto>(bodyText)
        val fechaIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())
        val lote = ErpExportResponseDto(
            loteId = "ERP-LOTE-${System.currentTimeMillis() % 100000}",
            codigoPagoErp = req.codigoPagoErp,
            cantidadProcesada = req.rendicionIds.size,
            estadoErp = "PROCESADO_OK",
            fechaProcesamiento = fechaIso
        )
        return jsonResponse(request, 200, json.encodeToString(lote))
    }

    private fun readRequestBody(request: Request): String {
        val body = request.body ?: return ""
        val buffer = Buffer()
        body.writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun jsonResponse(request: Request, code: Int, payload: String): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .header("Content-Type", "application/json; charset=UTF-8")
            .body(payload.toResponseBody(jsonMediaType))
            .build()
    }
}
