package cl.duoc.teqgastos.data.remote.mock

import cl.duoc.teqgastos.data.local.entities.GastoEntity
import cl.duoc.teqgastos.data.local.entities.RendicionEntity
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.remote.core.ApiRuntimeConfig
import cl.duoc.teqgastos.data.remote.core.RetrofitClientFactory
import cl.duoc.teqgastos.data.remote.dto.ActualizarEstadoRequestDto
import cl.duoc.teqgastos.data.remote.dto.ActualizarRendicionRequestDto
import cl.duoc.teqgastos.data.remote.dto.ApiErrorResponseDto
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
 *   HTTP a través del pipeline real de Retrofit + OkHttp + AuthInterceptor + Kotlinx Serialization,
 *   manteniendo estado coherente de rendiciones, gastos, traslados TeqRuta y cierres ERP.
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
    private val teqRutaSequence = AtomicInteger(4020)
    private val catalogoSequence = AtomicInteger(30)
    private val rendicionesStore = ConcurrentHashMap<Int, RendicionDto>()
    private val catalogosStore = ConcurrentHashMap<Int, OpcionCatalogoDto>()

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

    init {
        inicializarDatosSemillaMock()
        inicializarCatalogosMock()
    }

    private fun inicializarCatalogosMock() {
        val opciones = listOf(
            OpcionCatalogoDto(1, "CENTRO_COSTO", "CC-104 · Operaciones Concepción", "CC-104 · Operaciones Concepción", null, "Sede Central Biobío", 1),
            OpcionCatalogoDto(2, "CENTRO_COSTO", "CC-MANT-CLINICO-01 · Hospital Regional", "CC-MANT-CLINICO-01 · Hospital Regional", null, "Soporte Imagenología", 2),
            OpcionCatalogoDto(3, "CENTRO_COSTO", "CC-208 · Soporte Biomédico Sur", "CC-208 · Soporte Biomédico Sur", null, "Terreno Los Ángeles / Chillán", 3),
            OpcionCatalogoDto(4, "CENTRO_COSTO", "CC-310 · Clínica Biobío Urgencias", "CC-310 · Clínica Biobío Urgencias", null, "Guardia Biomédica 24/7", 4),
            OpcionCatalogoDto(5, "MEDIO_PAGO", RendicionEntity.MEDIO_FONDO_POR_RENDIR, "Fondo por Rendir", null, "Asignación anticipada técnico", 1),
            OpcionCatalogoDto(6, "MEDIO_PAGO", RendicionEntity.MEDIO_TARJETA_CORPORATIVA, "Tarjeta Corporativa", null, "Cargo directo TEQMED SPA", 2),
            OpcionCatalogoDto(7, "MEDIO_PAGO", RendicionEntity.MEDIO_DINERO_PROPIO, "Dinero Propio (Reembolso)", null, "Reembolso vía nómina ERP", 3),
            OpcionCatalogoDto(8, "MEDIO_PAGO", "TRANSFERENCIA_URGENCIA", "Transferencia Directa Terreno", null, "Autorización inmediata Jefatura", 4),
            OpcionCatalogoDto(9, "CATEGORIA_GASTO", GastoEntity.CAT_ALIMENTACION, "Alimentación", 15_000.0, "$15.000/día", 1),
            OpcionCatalogoDto(10, "CATEGORIA_GASTO", GastoEntity.CAT_ALOJAMIENTO, "Alojamiento", 65_000.0, "$65.000/noche", 2),
            OpcionCatalogoDto(11, "CATEGORIA_GASTO", GastoEntity.CAT_COMBUSTIBLE, "Combustible", 60_000.0, "$60.000/carga", 3),
            OpcionCatalogoDto(12, "CATEGORIA_GASTO", GastoEntity.CAT_PEAJE_ESTACIONAMIENTO, "Peaje / Estac.", 25_000.0, "$25.000/evento", 4),
            OpcionCatalogoDto(13, "CATEGORIA_GASTO", GastoEntity.CAT_INSUMOS, "Insumos", 50_000.0, "$50.000/compra", 5),
            OpcionCatalogoDto(14, "MONEDA", GastoEntity.MONEDA_CLP, "CLP", null, "Peso Chileno", 1),
            OpcionCatalogoDto(15, "MONEDA", GastoEntity.MONEDA_UF, "UF", null, "Unidad de Fomento (mindicador.cl)", 2),
            OpcionCatalogoDto(16, "MONEDA", GastoEntity.MONEDA_USD, "USD", null, "Dólar Observado (mindicador.cl)", 3),
            OpcionCatalogoDto(17, "MOTIVO_REVISION", "COMPROBANTE_ILEGIBLE", "Comprobante fotográfico ilegible o borroso", null, "Solicitar nueva fotografía", 1),
            OpcionCatalogoDto(18, "MOTIVO_REVISION", "SUPERA_TOPE", "Monto excede tope corporativo autorizado por TEQMED SPA", null, "Requiere ajuste o rechazo", 2),
            OpcionCatalogoDto(19, "MOTIVO_REVISION", "FALTA_OT_CLINICA", "Falta indicar número de Orden de Trabajo clínica", null, "Observación subsanable", 3),
            OpcionCatalogoDto(20, "MOTIVO_REVISION", "FOLIO_NO_COINCIDE", "RUT o folio ingresado no coincide con boleta adjunta", null, "Corregir datos tributarios", 4)
        )
        opciones.forEach { catalogosStore[it.id] = it }
    }

    private fun inicializarDatosSemillaMock() {
        val ahora = System.currentTimeMillis()
        val semillas = listOf(
            RendicionDto(
                id = 1,
                remoteId = "SRV-SEED-001",
                tecnicoId = 1,
                nombreTecnico = "Camila Torres",
                centroCosto = "CC-104 · Operaciones Norte",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = ahora - 36_000_000L,
                montoTotalClp = 14990.0,
                estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA,
                gastos = listOf(
                    GastoDto(
                        id = 1,
                        rendicionId = 1,
                        rutProveedor = "17.982.341-2",
                        folioBoleta = "008321",
                        fechaGastoMillis = ahora - 36_000_000L,
                        categoria = GastoEntity.CAT_ALIMENTACION,
                        moneda = GastoEntity.MONEDA_CLP,
                        montoOriginal = 14990.0,
                        montoConvertidoClp = 14990.0,
                        fotoUri = "content://teqgastos/boletas/IMG_3841.jpg",
                        latitud = -36.8270,
                        longitud = -73.0503,
                        direccionGps = "Av. Bernardo O'Higgins, Concepción",
                        origenTeqRuta = false
                    )
                )
            ),
            RendicionDto(
                id = 2,
                remoteId = "SRV-SEED-002",
                tecnicoId = 1,
                nombreTecnico = "Diego Soto",
                centroCosto = "CC-104 · Operaciones Norte",
                medioPago = RendicionEntity.MEDIO_TARJETA_CORPORATIVA,
                fechaCreacion = ahora - 72_000_000L,
                montoTotalClp = 58700.0,
                estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA,
                gastos = listOf(
                    GastoDto(
                        id = 2,
                        rendicionId = 2,
                        rutProveedor = "16.440.828-6",
                        folioBoleta = "114209",
                        fechaGastoMillis = ahora - 72_000_000L,
                        categoria = GastoEntity.CAT_COMBUSTIBLE,
                        moneda = GastoEntity.MONEDA_CLP,
                        montoOriginal = 58700.0,
                        montoConvertidoClp = 58700.0,
                        fotoUri = "content://teqgastos/boletas/IMG_3842.jpg",
                        latitud = -36.7952,
                        longitud = -73.0631,
                        direccionGps = "Autopista Concepción - Talcahuano",
                        origenTeqRuta = false
                    )
                )
            ),
            RendicionDto(
                id = 3,
                remoteId = "SRV-SEED-003",
                tecnicoId = 1,
                nombreTecnico = "Martín Rojas",
                centroCosto = "CC-MANT-CLINICO-01",
                medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
                fechaCreacion = ahora - 86_400_000L,
                montoTotalClp = 65000.0,
                estado = RendicionEntity.ESTADO_PENDIENTE_JEFATURA,
                gastos = listOf(
                    GastoDto(
                        id = 3,
                        rendicionId = 3,
                        rutProveedor = "18.223.901-4",
                        folioBoleta = "003118",
                        fechaGastoMillis = ahora - 86_400_000L,
                        categoria = GastoEntity.CAT_ALOJAMIENTO,
                        moneda = GastoEntity.MONEDA_CLP,
                        montoOriginal = 65000.0,
                        montoConvertidoClp = 65000.0,
                        fotoUri = "content://teqgastos/boletas/IMG_3843.jpg",
                        latitud = -36.8260,
                        longitud = -73.0445,
                        direccionGps = "Barros Arana, Concepción",
                        origenTeqRuta = false
                    )
                )
            ),
            RendicionDto(
                id = 4,
                remoteId = "SRV-SEED-004",
                tecnicoId = 1,
                nombreTecnico = "Paula Díaz",
                centroCosto = "CC-104 · Operaciones Norte",
                medioPago = RendicionEntity.MEDIO_DINERO_PROPIO,
                fechaCreacion = ahora - 120_000_000L,
                montoTotalClp = 18500.0,
                estado = RendicionEntity.ESTADO_APROBADA,
                comentarioRevision = "Aprobado conforme a política de peajes TeqRuta",
                gastos = listOf(
                    GastoDto(
                        id = 4,
                        rendicionId = 4,
                        rutProveedor = "19.118.220-1",
                        folioBoleta = "006742",
                        fechaGastoMillis = ahora - 120_000_000L,
                        categoria = GastoEntity.CAT_PEAJE_ESTACIONAMIENTO,
                        moneda = GastoEntity.MONEDA_CLP,
                        montoOriginal = 18500.0,
                        montoConvertidoClp = 18500.0,
                        fotoUri = "content://teqgastos/boletas/IMG_3844.jpg",
                        latitud = -36.8270,
                        longitud = -73.0503,
                        direccionGps = "Ruta del Itata, Región del Biobío",
                        origenTeqRuta = true
                    )
                )
            )
        )
        semillas.forEach { rendicionesStore[it.id] = it }
    }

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

            method == "GET" && path.endsWith("/auth/usuarios") ->
                jsonResponse(request, 200, json.encodeToString(demoUsers))

            method == "GET" && (path.endsWith("/catalogos") || path.endsWith("/rendiciones/catalogos")) ->
                handleObtenerCatalogos(request)

            method == "POST" && path.endsWith("/catalogos") ->
                handleCrearOpcionCatalogo(request, bodyText)

            method == "GET" && path.endsWith("/rendiciones") -> handleListarRendiciones(request)

            method == "POST" && path.endsWith("/rendiciones") -> handleCrearRendicion(request, bodyText)

            method == "PUT" && Regex("/rendiciones/\\d+$").containsMatchIn(path) ->
                handleEditarRendicion(request, path, bodyText)

            method == "DELETE" && Regex("/rendiciones/\\d+$").containsMatchIn(path) ->
                handleEliminarRendicion(request, path)

            method == "POST" && path.contains("/rendiciones/") && path.endsWith("/gastos") ->
                handleRegistrarGasto(request, path, bodyText)

            method == "PATCH" && path.contains("/rendiciones/") && path.endsWith("/estado") ->
                handleActualizarEstado(request, path, bodyText)

            method == "DELETE" && path.contains("/rendiciones/") && path.contains("/gastos/") ->
                handleEliminarGasto(request, path)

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

    private fun handleListarRendiciones(request: Request): Response {
        val rolFiltro = request.url.queryParameter("rol")?.trim()?.uppercase(Locale.US)
        val estadoFiltro = request.url.queryParameter("estado")?.trim()

        val lista = rendicionesStore.values
            .filter { dto ->
                val pasaRol = when (rolFiltro) {
                    UsuarioEntity.ROL_FINANZAS ->
                        dto.estado == RendicionEntity.ESTADO_APROBADA ||
                            dto.estado == RendicionEntity.ESTADO_PAGADA_ERP
                    UsuarioEntity.ROL_JEFATURA ->
                        dto.estado != RendicionEntity.ESTADO_BORRADOR
                    else -> true
                }
                val pasaEstado = estadoFiltro.isNullOrBlank() ||
                    dto.estado.equals(estadoFiltro, ignoreCase = true)
                pasaRol && pasaEstado
            }
            .sortedByDescending { it.fechaCreacion }

        return jsonResponse(request, 200, json.encodeToString(lista))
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
        val gastosNormalizados = req.gastos.map { g ->
            g.copy(
                id = if (g.id > 0) g.id else gastoSequence.incrementAndGet(),
                rendicionId = seqId
            )
        }
        val montoCalculado = if (gastosNormalizados.isNotEmpty()) {
            gastosNormalizados.sumOf { it.montoConvertidoClp }
        } else {
            req.montoTotalClp
        }
        val creada = RendicionDto(
            id = seqId,
            remoteId = "SRV-REND-$seqId",
            tecnicoId = req.tecnicoId,
            nombreTecnico = req.nombreTecnico,
            centroCosto = req.centroCosto,
            medioPago = req.medioPago,
            fechaCreacion = req.fechaCreacion,
            montoTotalClp = montoCalculado,
            estado = req.estado,
            gastos = gastosNormalizados
        )
        rendicionesStore[seqId] = creada
        return jsonResponse(request, 201, json.encodeToString(creada))
    }

    private fun handleEditarRendicion(request: Request, path: String, bodyText: String): Response {
        val req = json.decodeFromString<ActualizarRendicionRequestDto>(bodyText)
        val rendicionId = Regex("/rendiciones/(\\d+)$").find(path)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val existente = rendicionesStore[rendicionId] ?: RendicionDto(
            id = rendicionId,
            remoteId = "SRV-REND-$rendicionId",
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz",
            centroCosto = req.centroCosto,
            medioPago = req.medioPago,
            fechaCreacion = System.currentTimeMillis(),
            montoTotalClp = 0.0,
            estado = req.estado ?: RendicionEntity.ESTADO_BORRADOR
        )
        val editada = existente.copy(
            centroCosto = req.centroCosto.ifBlank { existente.centroCosto },
            medioPago = req.medioPago.ifBlank { existente.medioPago },
            estado = req.estado ?: existente.estado,
            comentarioRevision = req.comentarioRevision ?: existente.comentarioRevision
        )
        rendicionesStore[rendicionId] = editada
        return jsonResponse(request, 200, json.encodeToString(editada))
    }

    private fun handleEliminarRendicion(request: Request, path: String): Response {
        val rendicionId = Regex("/rendiciones/(\\d+)$").find(path)?.groupValues?.get(1)?.toIntOrNull()
        if (rendicionId != null) {
            rendicionesStore.remove(rendicionId)
        }
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(204)
            .message("No Content")
            .body("".toResponseBody(jsonMediaType))
            .build()
    }

    private fun handleRegistrarGasto(request: Request, path: String, bodyText: String): Response {
        val gastoReq = json.decodeFromString<GastoDto>(bodyText)
        val rendicionId = Regex("/rendiciones/(\\d+)/gastos").find(path)?.groupValues?.get(1)?.toIntOrNull()
            ?: gastoReq.rendicionId
        val creado = gastoReq.copy(
            id = if (gastoReq.id > 0) gastoReq.id else gastoSequence.incrementAndGet(),
            rendicionId = rendicionId
        )

        rendicionesStore[rendicionId]?.let { existente ->
            val sinPrevio = existente.gastos.filterNot {
                it.id == creado.id ||
                    (it.rutProveedor.equals(creado.rutProveedor, ignoreCase = true) &&
                        it.folioBoleta.equals(creado.folioBoleta, ignoreCase = true))
            }
            val nuevosGastos = sinPrevio + creado
            rendicionesStore[rendicionId] = existente.copy(
                gastos = nuevosGastos,
                montoTotalClp = nuevosGastos.sumOf { it.montoConvertidoClp }
            )
        }

        return jsonResponse(request, 201, json.encodeToString(creado))
    }

    private fun handleEliminarGasto(request: Request, path: String): Response {
        val match = Regex("/rendiciones/(\\d+)/gastos/(\\d+)").find(path)
        val rendicionId = match?.groupValues?.get(1)?.toIntOrNull()
        val gastoId = match?.groupValues?.get(2)?.toIntOrNull()

        if (rendicionId != null && gastoId != null) {
            rendicionesStore[rendicionId]?.let { existente ->
                val restantes = existente.gastos.filterNot { it.id == gastoId }
                rendicionesStore[rendicionId] = existente.copy(
                    gastos = restantes,
                    montoTotalClp = restantes.sumOf { it.montoConvertidoClp }
                )
            }
        }

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(204)
            .message("No Content")
            .body("".toResponseBody(jsonMediaType))
            .build()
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
            medioPago = RendicionEntity.MEDIO_FONDO_POR_RENDIR,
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
        val seq = teqRutaSequence.incrementAndGet()
        val dto = TeqRutaTrasladoDto(
            codigoRuta = "TEQRUTA-BIO-$seq",
            origen = "Base TEQMED Concepción",
            destino = "Hospital Las Higueras, Talcahuano",
            distanciaKm = 34.8,
            peajeClp = 4800.0,
            combustibleClp = 22500.0,
            rutPeaje = "76.543.210-K",
            rutCombustible = "99.520.000-7",
            folioPeaje = "80$seq",
            folioCombustible = "90$seq",
            latitud = NativeResourcesHelper.DEFAULT_LAT_CONCEPCION,
            longitud = NativeResourcesHelper.DEFAULT_LON_CONCEPCION,
            direccionGps = "Autopista Concepción - Talcahuano, Biobío",
            timestampMillis = ahora
        )
        return jsonResponse(request, 200, json.encodeToString(dto))
    }

    private fun handleErpExport(request: Request, bodyText: String): Response {
        val req = json.decodeFromString<ErpExportRequestDto>(bodyText)
        req.rendicionIds.forEach { rendId ->
            rendicionesStore[rendId]?.let { existente ->
                rendicionesStore[rendId] = existente.copy(
                    estado = RendicionEntity.ESTADO_PAGADA_ERP,
                    codigoPagoFinanzas = req.codigoPagoErp
                )
            }
        }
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

    private fun handleObtenerCatalogos(request: Request): Response {
        val todos = catalogosStore.values.sortedWith(compareBy<OpcionCatalogoDto> { it.orden }.thenBy { it.id })
        val dto = CatalogosFormularioDto(
            centrosCosto = todos.filter { it.tipo.equals("CENTRO_COSTO", ignoreCase = true) },
            mediosPago = todos.filter { it.tipo.equals("MEDIO_PAGO", ignoreCase = true) },
            categoriasGasto = todos.filter { it.tipo.equals("CATEGORIA_GASTO", ignoreCase = true) },
            monedas = todos.filter { it.tipo.equals("MONEDA", ignoreCase = true) },
            motivosRevision = todos.filter { it.tipo.equals("MOTIVO_REVISION", ignoreCase = true) },
            fuente = "API Mock REST (Catalogos)",
            timestamp = System.currentTimeMillis()
        )
        return jsonResponse(request, 200, json.encodeToString(dto))
    }

    private fun handleCrearOpcionCatalogo(request: Request, bodyText: String): Response {
        val cmd = json.decodeFromString<OpcionCatalogoDto>(bodyText)
        val id = catalogoSequence.incrementAndGet()
        val creado = cmd.copy(id = id, tipo = cmd.tipo.trim().uppercase(Locale.US))
        catalogosStore[id] = creado
        return jsonResponse(request, 201, json.encodeToString(creado))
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
