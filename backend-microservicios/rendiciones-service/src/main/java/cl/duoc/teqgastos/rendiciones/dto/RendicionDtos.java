package cl.duoc.teqgastos.rendiciones.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public final class RendicionDtos {
    private RendicionDtos() {}

    public record GastoPayload(
            @JsonProperty("id") Integer id,
            @JsonProperty("rendicion_id") Integer rendicionId,
            @JsonProperty("rut_proveedor") String rutProveedor,
            @JsonProperty("folio_boleta") String folioBoleta,
            @JsonProperty("fecha_gasto_millis") Long fechaGastoMillis,
            @JsonProperty("categoria") String categoria,
            @JsonProperty("moneda") String moneda,
            @JsonProperty("monto_original") Double montoOriginal,
            @JsonProperty("monto_convertido_clp") Double montoConvertidoClp,
            @JsonProperty("foto_uri") String fotoUri,
            @JsonProperty("latitud") Double latitud,
            @JsonProperty("longitud") Double longitud,
            @JsonProperty("direccion_gps") String direccionGps,
            @JsonProperty("origen_teqruta") Boolean origenTeqRuta
    ) {}

    public record RendicionPayload(
            @JsonProperty("id") Integer id,
            @JsonProperty("remote_id") String remoteId,
            @JsonProperty("tecnico_id") Integer tecnicoId,
            @JsonProperty("nombre_tecnico") String nombreTecnico,
            @JsonProperty("centro_costo") String centroCosto,
            @JsonProperty("medio_pago") String medioPago,
            @JsonProperty("fecha_creacion") Long fechaCreacion,
            @JsonProperty("monto_total_clp") Double montoTotalClp,
            @JsonProperty("estado") String estado,
            @JsonProperty("comentario_revision") String comentarioRevision,
            @JsonProperty("codigo_pago_finanzas") String codigoPagoFinanzas,
            @JsonProperty("gastos") List<GastoPayload> gastos
    ) {}

    public record NuevaRendicionCmd(
            @JsonProperty("tecnico_id") Integer tecnicoId,
            @JsonProperty("nombre_tecnico") String nombreTecnico,
            @JsonProperty("centro_costo") String centroCosto,
            @JsonProperty("medio_pago") String medioPago,
            @JsonProperty("fecha_creacion") Long fechaCreacion,
            @JsonProperty("monto_total_clp") Double montoTotalClp,
            @JsonProperty("estado") String estado,
            @JsonProperty("gastos") List<GastoPayload> gastos
    ) {}

    public record EditarRendicionCmd(
            @JsonProperty("centro_costo") String centroCosto,
            @JsonProperty("medio_pago") String medioPago,
            @JsonProperty("estado") String estado,
            @JsonProperty("comentario_revision") String comentarioRevision
    ) {}

    public record CambioEstadoCmd(
            @JsonProperty("nuevo_estado") String nuevoEstado,
            @JsonProperty("comentario_revision") String comentarioRevision,
            @JsonProperty("codigo_pago_finanzas") String codigoPagoFinanzas
    ) {}
}
