package cl.duoc.teqgastos.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs del contrato REST corporativo de TeqGastos (compatible con backend propio, ngrok o Mock Interceptor).
 */

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class LoginResponseDto(
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("token_type")
    val tokenType: String = "Bearer",
    @SerialName("expires_in")
    val expiresInSeconds: Long = 3600L,
    val usuario: UsuarioDto
)

@Serializable
data class UsuarioDto(
    val id: Int,
    val nombre: String,
    val email: String,
    val rol: String,
    @SerialName("centro_costo_autorizado")
    val centroCostoAutorizado: String
)

@Serializable
data class CrearRendicionRequestDto(
    @SerialName("tecnico_id")
    val tecnicoId: Int,
    @SerialName("nombre_tecnico")
    val nombreTecnico: String,
    @SerialName("centro_costo")
    val centroCosto: String,
    @SerialName("medio_pago")
    val medioPago: String,
    @SerialName("fecha_creacion")
    val fechaCreacion: Long,
    @SerialName("monto_total_clp")
    val montoTotalClp: Double = 0.0,
    val estado: String = "BORRADOR",
    val gastos: List<GastoDto> = emptyList()
)

@Serializable
data class ActualizarRendicionRequestDto(
    @SerialName("centro_costo")
    val centroCosto: String,
    @SerialName("medio_pago")
    val medioPago: String,
    val estado: String? = null,
    @SerialName("comentario_revision")
    val comentarioRevision: String? = null
)

@Serializable
data class ActualizarEstadoRequestDto(
    @SerialName("nuevo_estado")
    val nuevoEstado: String,
    @SerialName("comentario_revision")
    val comentarioRevision: String? = null,
    @SerialName("codigo_pago_finanzas")
    val codigoPagoFinanzas: String? = null
)

@Serializable
data class RendicionDto(
    val id: Int = 0,
    @SerialName("remote_id")
    val remoteId: String? = null,
    @SerialName("tecnico_id")
    val tecnicoId: Int,
    @SerialName("nombre_tecnico")
    val nombreTecnico: String,
    @SerialName("centro_costo")
    val centroCosto: String,
    @SerialName("medio_pago")
    val medioPago: String,
    @SerialName("fecha_creacion")
    val fechaCreacion: Long,
    @SerialName("monto_total_clp")
    val montoTotalClp: Double = 0.0,
    val estado: String,
    @SerialName("comentario_revision")
    val comentarioRevision: String? = null,
    @SerialName("codigo_pago_finanzas")
    val codigoPagoFinanzas: String? = null,
    val gastos: List<GastoDto> = emptyList()
)

@Serializable
data class GastoDto(
    val id: Int = 0,
    @SerialName("rendicion_id")
    val rendicionId: Int,
    @SerialName("rut_proveedor")
    val rutProveedor: String,
    @SerialName("folio_boleta")
    val folioBoleta: String,
    @SerialName("fecha_gasto_millis")
    val fechaGastoMillis: Long,
    val categoria: String,
    val moneda: String,
    @SerialName("monto_original")
    val montoOriginal: Double,
    @SerialName("monto_convertido_clp")
    val montoConvertidoClp: Double,
    @SerialName("foto_uri")
    val fotoUri: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    @SerialName("direccion_gps")
    val direccionGps: String? = null,
    @SerialName("origen_teqruta")
    val origenTeqRuta: Boolean = false
)

@Serializable
data class TeqRutaTrasladoDto(
    @SerialName("codigo_ruta")
    val codigoRuta: String,
    val origen: String,
    val destino: String,
    @SerialName("distancia_km")
    val distanciaKm: Double,
    @SerialName("peaje_clp")
    val peajeClp: Double,
    @SerialName("combustible_clp")
    val combustibleClp: Double,
    @SerialName("rut_peaje")
    val rutPeaje: String,
    @SerialName("rut_combustible")
    val rutCombustible: String,
    @SerialName("folio_peaje")
    val folioPeaje: String,
    @SerialName("folio_combustible")
    val folioCombustible: String,
    val latitud: Double,
    val longitud: Double,
    @SerialName("direccion_gps")
    val direccionGps: String? = null,
    @SerialName("timestamp_millis")
    val timestampMillis: Long
)

@Serializable
data class ErpExportRequestDto(
    @SerialName("codigo_pago_erp")
    val codigoPagoErp: String,
    @SerialName("rendicion_ids")
    val rendicionIds: List<Int>,
    @SerialName("monto_total_clp")
    val montoTotalClp: Double
)

@Serializable
data class ErpExportResponseDto(
    @SerialName("lote_id")
    val loteId: String,
    @SerialName("codigo_pago_erp")
    val codigoPagoErp: String,
    @SerialName("cantidad_procesada")
    val cantidadProcesada: Int,
    @SerialName("estado_erp")
    val estadoErp: String,
    @SerialName("fecha_procesamiento")
    val fechaProcesamiento: String
)

@Serializable
data class ApiHealthDto(
    val status: String,
    val service: String = "TeqGastos API",
    val version: String = "1.0.0",
    val mode: String = "REMOTE",
    val timestamp: Long = 0L
)

@Serializable
data class ApiErrorResponseDto(
    val error: String = "API_ERROR",
    val message: String = "Error en el servidor"
)

@Serializable
data class OpcionCatalogoDto(
    val id: Int = 0,
    val tipo: String,
    val codigo: String,
    val etiqueta: String,
    @SerialName("tope_maximo_clp")
    val topeMaximoClp: Double? = null,
    val subtitulo: String? = null,
    val orden: Int = 0
)

@Serializable
data class CatalogosFormularioDto(
    @SerialName("centros_costo")
    val centrosCosto: List<OpcionCatalogoDto> = emptyList(),
    @SerialName("medios_pago")
    val mediosPago: List<OpcionCatalogoDto> = emptyList(),
    @SerialName("categorias_gasto")
    val categoriasGasto: List<OpcionCatalogoDto> = emptyList(),
    val monedas: List<OpcionCatalogoDto> = emptyList(),
    @SerialName("motivos_revision")
    val motivosRevision: List<OpcionCatalogoDto> = emptyList(),
    val fuente: String = "Spring Boot API",
    val timestamp: Long = 0L
)
