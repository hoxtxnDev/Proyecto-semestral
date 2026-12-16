package cl.duoc.teqgastos.rendiciones.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "CATALOGO_OPCIONES")
public class CatalogoOpcionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 40)
    private String tipo;

    @Column(nullable = false, length = 120)
    private String codigo;

    @Column(nullable = false, length = 160)
    private String etiqueta;

    @Column(name = "tope_maximo_clp")
    private Double topeMaximoClp;

    @Column(length = 120)
    private String subtitulo;

    @Column(nullable = false)
    private Integer orden = 0;

    @Column(nullable = false)
    private Boolean activo = true;

    public CatalogoOpcionJpaEntity() {}

    public CatalogoOpcionJpaEntity(
            String tipo,
            String codigo,
            String etiqueta,
            Double topeMaximoClp,
            String subtitulo,
            Integer orden
    ) {
        this.tipo = tipo;
        this.codigo = codigo;
        this.etiqueta = etiqueta;
        this.topeMaximoClp = topeMaximoClp;
        this.subtitulo = subtitulo;
        this.orden = orden != null ? orden : 0;
        this.activo = true;
    }

    public Integer getId() { return id; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getEtiqueta() { return etiqueta; }
    public void setEtiqueta(String etiqueta) { this.etiqueta = etiqueta; }
    public Double getTopeMaximoClp() { return topeMaximoClp; }
    public void setTopeMaximoClp(Double topeMaximoClp) { this.topeMaximoClp = topeMaximoClp; }
    public String getSubtitulo() { return subtitulo; }
    public void setSubtitulo(String subtitulo) { this.subtitulo = subtitulo; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
}
