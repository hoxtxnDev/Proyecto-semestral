package cl.duoc.teqgastos.rendiciones.service;

import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.CambioEstadoCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.CatalogosFormularioPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.EditarRendicionCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.GastoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.NuevaRendicionCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.OpcionCatalogoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.RendicionPayload;
import cl.duoc.teqgastos.rendiciones.entity.CatalogoOpcionJpaEntity;
import cl.duoc.teqgastos.rendiciones.entity.GastoJpaEntity;
import cl.duoc.teqgastos.rendiciones.entity.RendicionJpaEntity;
import cl.duoc.teqgastos.rendiciones.repository.CatalogoOpcionRepository;
import cl.duoc.teqgastos.rendiciones.repository.RendicionRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TeqRendicionManager {

    private final RendicionRepository repo;
    private final CatalogoOpcionRepository catalogoRepo;

    public TeqRendicionManager(RendicionRepository repo, CatalogoOpcionRepository catalogoRepo) {
        this.repo = repo;
        this.catalogoRepo = catalogoRepo;
    }

    @Transactional(readOnly = true)
    public CatalogosFormularioPayload consultarCatalogosFormulario() {
        List<OpcionCatalogoPayload> activos = catalogoRepo.findByActivoTrueOrderByOrdenAscIdAsc()
                .stream()
                .map(this::mapearOpcionCatalogo)
                .toList();
        return new CatalogosFormularioPayload(
                filtrarCatalogo(activos, "CENTRO_COSTO"),
                filtrarCatalogo(activos, "MEDIO_PAGO"),
                filtrarCatalogo(activos, "CATEGORIA_GASTO"),
                filtrarCatalogo(activos, "MONEDA"),
                filtrarCatalogo(activos, "MOTIVO_REVISION"),
                "Spring Boot H2 (CATALOGO_OPCIONES)",
                System.currentTimeMillis()
        );
    }

    public OpcionCatalogoPayload registrarOpcionCatalogo(OpcionCatalogoPayload cmd) {
        CatalogoOpcionJpaEntity op = new CatalogoOpcionJpaEntity(
                cmd.tipo() != null ? cmd.tipo().trim().toUpperCase(Locale.ROOT) : "CENTRO_COSTO",
                cmd.codigo() != null ? cmd.codigo().trim() : "NUEVO",
                cmd.etiqueta() != null ? cmd.etiqueta().trim() : "Nueva opción",
                cmd.topeMaximoClp(),
                cmd.subtitulo(),
                cmd.orden() != null ? cmd.orden() : 99
        );
        return mapearOpcionCatalogo(catalogoRepo.save(op));
    }

    public boolean eliminarOpcionCatalogo(Integer id) {
        if (!catalogoRepo.existsById(id)) return false;
        catalogoRepo.deleteById(id);
        return true;
    }

    private List<OpcionCatalogoPayload> filtrarCatalogo(List<OpcionCatalogoPayload> lista, String tipo) {
        return lista.stream().filter(o -> tipo.equalsIgnoreCase(o.tipo())).toList();
    }

    private OpcionCatalogoPayload mapearOpcionCatalogo(CatalogoOpcionJpaEntity e) {
        return new OpcionCatalogoPayload(
                e.getId(),
                e.getTipo(),
                e.getCodigo(),
                e.getEtiqueta(),
                e.getTopeMaximoClp(),
                e.getSubtitulo(),
                e.getOrden()
        );
    }

    @Transactional(readOnly = true)
    public List<RendicionPayload> consultarBandeja(String rol, String estado) {
        String rolKey = rol == null ? "" : rol.trim().toUpperCase(Locale.ROOT);
        String estadoKey = estado == null ? "" : estado.trim();
        return repo.findAllByOrderByFechaCreacionDesc().stream()
                .filter(item -> filtrarPorRol(item, rolKey) && filtrarPorEstado(item, estadoKey))
                .map(this::mapearRendicion)
                .toList();
    }

    private boolean filtrarPorRol(RendicionJpaEntity item, String rolKey) {
        if ("FINANZAS".equals(rolKey)) {
            return "APROBADA".equalsIgnoreCase(item.getEstado()) || "PAGADA_ERP".equalsIgnoreCase(item.getEstado());
        }
        if ("JEFATURA".equals(rolKey)) {
            return !"BORRADOR".equalsIgnoreCase(item.getEstado());
        }
        return true;
    }

    private boolean filtrarPorEstado(RendicionJpaEntity item, String estadoKey) {
        return estadoKey.isEmpty() || item.getEstado().equalsIgnoreCase(estadoKey);
    }

    @Transactional(readOnly = true)
    public Optional<RendicionPayload> buscarDetalle(Integer id) {
        return repo.findById(id).map(this::mapearRendicion);
    }

    public RendicionPayload registrarCarpeta(NuevaRendicionCmd cmd) {
        RendicionJpaEntity carpeta = new RendicionJpaEntity();
        carpeta.setTecnicoId(cmd.tecnicoId() != null ? cmd.tecnicoId() : 1);
        carpeta.setNombreTecnico(cmd.nombreTecnico() != null ? cmd.nombreTecnico() : "Carlos Muñoz");
        carpeta.setCentroCosto(cmd.centroCosto() != null ? cmd.centroCosto() : "CC-104");
        carpeta.setMedioPago(cmd.medioPago() != null ? cmd.medioPago() : "FONDO_POR_RENDIR");
        carpeta.setFechaCreacion(cmd.fechaCreacion() != null ? cmd.fechaCreacion() : System.currentTimeMillis());
        carpeta.setEstado(cmd.estado() != null ? cmd.estado() : "BORRADOR");

        if (cmd.gastos() != null && !cmd.gastos().isEmpty()) {
            cmd.gastos().forEach(boleta -> carpeta.agregarGasto(construirEntidadBoleta(boleta)));
        } else if (cmd.montoTotalClp() != null) {
            carpeta.setMontoTotalClp(cmd.montoTotalClp());
        }
        return mapearRendicion(repo.save(carpeta));
    }

    public Optional<RendicionPayload> editarCabecera(Integer id, EditarRendicionCmd cmd) {
        return repo.findById(id).map(carpeta -> {
            if (cmd.centroCosto() != null && !cmd.centroCosto().isBlank()) carpeta.setCentroCosto(cmd.centroCosto().trim());
            if (cmd.medioPago() != null && !cmd.medioPago().isBlank()) carpeta.setMedioPago(cmd.medioPago().trim());
            if (cmd.estado() != null && !cmd.estado().isBlank()) carpeta.setEstado(cmd.estado().trim());
            if (cmd.comentarioRevision() != null) carpeta.setComentarioRevision(cmd.comentarioRevision());
            return mapearRendicion(repo.save(carpeta));
        });
    }

    public Optional<RendicionPayload> transicionarEstado(Integer id, CambioEstadoCmd cmd) {
        return repo.findById(id).map(carpeta -> {
            if (cmd.nuevoEstado() != null && !cmd.nuevoEstado().isBlank()) carpeta.setEstado(cmd.nuevoEstado().trim());
            if (cmd.comentarioRevision() != null) carpeta.setComentarioRevision(cmd.comentarioRevision());
            if (cmd.codigoPagoFinanzas() != null) carpeta.setCodigoPagoFinanzas(cmd.codigoPagoFinanzas());
            return mapearRendicion(repo.save(carpeta));
        });
    }

    public boolean borrarCarpeta(Integer id) {
        if (!repo.existsById(id)) return false;
        repo.deleteById(id);
        return true;
    }

    public Optional<GastoPayload> anexarBoleta(Integer rendicionId, GastoPayload boleta) {
        return repo.findById(rendicionId).map(carpeta -> {
            carpeta.agregarGasto(construirEntidadBoleta(boleta));
            RendicionJpaEntity guardada = repo.save(carpeta);
            GastoJpaEntity ultima = guardada.getGastos().get(guardada.getGastos().size() - 1);
            return mapearBoleta(ultima);
        });
    }

    public boolean quitarBoleta(Integer rendicionId, Integer gastoId) {
        return repo.findById(rendicionId).map(carpeta -> {
            int conteoPrevio = carpeta.getGastos().size();
            carpeta.eliminarGastoPorId(gastoId);
            if (carpeta.getGastos().size() < conteoPrevio) {
                repo.save(carpeta);
                return true;
            }
            return false;
        }).orElse(false);
    }

    private GastoJpaEntity construirEntidadBoleta(GastoPayload p) {
        GastoJpaEntity e = new GastoJpaEntity();
        e.setRutProveedor(p.rutProveedor() != null ? p.rutProveedor() : "76.123.456-7");
        e.setFolioBoleta(p.folioBoleta() != null ? p.folioBoleta() : "1001");
        e.setFechaGastoMillis(p.fechaGastoMillis() != null ? p.fechaGastoMillis() : System.currentTimeMillis());
        e.setCategoria(p.categoria() != null ? p.categoria() : "ALIMENTACION");
        e.setMoneda(p.moneda() != null ? p.moneda() : "CLP");
        e.setMontoOriginal(p.montoOriginal() != null ? p.montoOriginal() : 0.0);
        e.setMontoConvertidoClp(p.montoConvertidoClp() != null ? p.montoConvertidoClp() : e.getMontoOriginal());
        e.setFotoUri(p.fotoUri());
        e.setLatitud(p.latitud());
        e.setLongitud(p.longitud());
        e.setDireccionGps(p.direccionGps());
        e.setOrigenTeqRuta(Boolean.TRUE.equals(p.origenTeqRuta()));
        return e;
    }

    private GastoPayload mapearBoleta(GastoJpaEntity g) {
        return new GastoPayload(
                g.getId(),
                g.getRendicion() != null ? g.getRendicion().getId() : 0,
                g.getRutProveedor(),
                g.getFolioBoleta(),
                g.getFechaGastoMillis(),
                g.getCategoria(),
                g.getMoneda(),
                g.getMontoOriginal(),
                g.getMontoConvertidoClp(),
                g.getFotoUri(),
                g.getLatitud(),
                g.getLongitud(),
                g.getDireccionGps(),
                g.getOrigenTeqRuta()
        );
    }

    private RendicionPayload mapearRendicion(RendicionJpaEntity r) {
        List<GastoPayload> boletas = r.getGastos().stream().map(this::mapearBoleta).toList();
        return new RendicionPayload(
                r.getId(),
                r.getRemoteId(),
                r.getTecnicoId(),
                r.getNombreTecnico(),
                r.getCentroCosto(),
                r.getMedioPago(),
                r.getFechaCreacion(),
                r.getMontoTotalClp(),
                r.getEstado(),
                r.getComentarioRevision(),
                r.getCodigoPagoFinanzas(),
                boletas
        );
    }
}
