package cl.duoc.teqgastos.rendiciones.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rendiciones")
public class RendicionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "tecnico_id", nullable = false)
    private Integer tecnicoId;

    @Column(name = "nombre_tecnico", nullable = false)
    private String nombreTecnico;

    @Column(name = "centro_costo", nullable = false)
    private String centroCosto;

    @Column(name = "medio_pago", nullable = false)
    private String medioPago;

    @Column(name = "fecha_creacion", nullable = false)
    private Long fechaCreacion;

    @Column(name = "monto_total_clp", nullable = false)
    private Double montoTotalClp = 0.0;

    @Column(nullable = false)
    private String estado = "BORRADOR";

    @Column(name = "comentario_revision", length = 500)
    private String comentarioRevision;

    @Column(name = "codigo_pago_finanzas")
    private String codigoPagoFinanzas;

    @OneToMany(mappedBy = "rendicion", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<GastoJpaEntity> gastos = new ArrayList<>();

    public void agregarGasto(GastoJpaEntity gasto) {
        gasto.setRendicion(this);
        this.gastos.add(gasto);
        recalcularMontoTotal();
    }

    public void eliminarGastoPorId(Integer gastoId) {
        this.gastos.removeIf(g -> g.getId() != null && g.getId().equals(gastoId));
        recalcularMontoTotal();
    }

    public void recalcularMontoTotal() {
        this.montoTotalClp = this.gastos.stream()
                .mapToDouble(g -> g.getMontoConvertidoClp() != null ? g.getMontoConvertidoClp() : 0.0)
                .sum();
    }

    public String getRemoteId() {
        return id != null ? "SRV-REND-" + id : null;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Integer tecnicoId) { this.tecnicoId = tecnicoId; }

    public String getNombreTecnico() { return nombreTecnico; }
    public void setNombreTecnico(String nombreTecnico) { this.nombreTecnico = nombreTecnico; }

    public String getCentroCosto() { return centroCosto; }
    public void setCentroCosto(String centroCosto) { this.centroCosto = centroCosto; }

    public String getMedioPago() { return medioPago; }
    public void setMedioPago(String medioPago) { this.medioPago = medioPago; }

    public Long getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(Long fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public Double getMontoTotalClp() { return montoTotalClp; }
    public void setMontoTotalClp(Double montoTotalClp) { this.montoTotalClp = montoTotalClp; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getComentarioRevision() { return comentarioRevision; }
    public void setComentarioRevision(String comentarioRevision) { this.comentarioRevision = comentarioRevision; }

    public String getCodigoPagoFinanzas() { return codigoPagoFinanzas; }
    public void setCodigoPagoFinanzas(String codigoPagoFinanzas) { this.codigoPagoFinanzas = codigoPagoFinanzas; }

    public List<GastoJpaEntity> getGastos() { return gastos; }
    public void setGastos(List<GastoJpaEntity> gastos) { this.gastos = gastos; }
}
