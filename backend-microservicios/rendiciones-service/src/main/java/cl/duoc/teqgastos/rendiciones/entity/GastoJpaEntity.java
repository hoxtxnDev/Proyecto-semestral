package cl.duoc.teqgastos.rendiciones.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "gastos")
public class GastoJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rendicion_id", nullable = false)
    private RendicionJpaEntity rendicion;

    @Column(name = "rut_proveedor", nullable = false)
    private String rutProveedor;

    @Column(name = "folio_boleta", nullable = false)
    private String folioBoleta;

    @Column(name = "fecha_gasto_millis", nullable = false)
    private Long fechaGastoMillis;

    @Column(nullable = false)
    private String categoria;

    @Column(nullable = false)
    private String moneda;

    @Column(name = "monto_original", nullable = false)
    private Double montoOriginal;

    @Column(name = "monto_convertido_clp", nullable = false)
    private Double montoConvertidoClp;

    @Column(name = "foto_uri", length = 500)
    private String fotoUri;

    private Double latitud;
    private Double longitud;

    @Column(name = "direccion_gps", length = 300)
    private String direccionGps;

    @Column(name = "origen_teqruta", nullable = false)
    private Boolean origenTeqRuta = false;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public RendicionJpaEntity getRendicion() { return rendicion; }
    public void setRendicion(RendicionJpaEntity rendicion) { this.rendicion = rendicion; }

    public String getRutProveedor() { return rutProveedor; }
    public void setRutProveedor(String rutProveedor) { this.rutProveedor = rutProveedor; }

    public String getFolioBoleta() { return folioBoleta; }
    public void setFolioBoleta(String folioBoleta) { this.folioBoleta = folioBoleta; }

    public Long getFechaGastoMillis() { return fechaGastoMillis; }
    public void setFechaGastoMillis(Long fechaGastoMillis) { this.fechaGastoMillis = fechaGastoMillis; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getMoneda() { return moneda; }
    public void setMoneda(String moneda) { this.moneda = moneda; }

    public Double getMontoOriginal() { return montoOriginal; }
    public void setMontoOriginal(Double montoOriginal) { this.montoOriginal = montoOriginal; }

    public Double getMontoConvertidoClp() { return montoConvertidoClp; }
    public void setMontoConvertidoClp(Double montoConvertidoClp) { this.montoConvertidoClp = montoConvertidoClp; }

    public String getFotoUri() { return fotoUri; }
    public void setFotoUri(String fotoUri) { this.fotoUri = fotoUri; }

    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }

    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }

    public String getDireccionGps() { return direccionGps; }
    public void setDireccionGps(String direccionGps) { this.direccionGps = direccionGps; }

    public Boolean getOrigenTeqRuta() { return origenTeqRuta; }
    public void setOrigenTeqRuta(Boolean origenTeqRuta) { this.origenTeqRuta = origenTeqRuta; }
}
