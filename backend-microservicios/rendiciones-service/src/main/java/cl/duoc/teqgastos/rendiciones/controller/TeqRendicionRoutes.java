package cl.duoc.teqgastos.rendiciones.controller;

import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.CambioEstadoCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.EditarRendicionCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.GastoPayload;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.NuevaRendicionCmd;
import cl.duoc.teqgastos.rendiciones.dto.RendicionDtos.OpcionCatalogoPayload;
import cl.duoc.teqgastos.rendiciones.service.TeqRendicionManager;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

@Configuration
public class TeqRendicionRoutes {

    @Bean
    public RouterFunction<ServerResponse> endpointsRendicionesTeqMed(TeqRendicionManager manager) {
        return RouterFunctions.route()
                .GET("/api/v1/rendiciones/health", req -> ServerResponse.ok().body(Map.of(
                        "status", "UP",
                        "service", "rendiciones-service",
                        "mode", "SPRING_BOOT",
                        "timestamp", System.currentTimeMillis()
                )))
                .GET("/api/v1/catalogos", req -> ServerResponse.ok().body(manager.consultarCatalogosFormulario()))
                .GET("/api/v1/rendiciones/catalogos", req -> ServerResponse.ok().body(manager.consultarCatalogosFormulario()))
                .POST("/api/v1/catalogos", req -> {
                    OpcionCatalogoPayload cmd = req.body(OpcionCatalogoPayload.class);
                    return ServerResponse.status(HttpStatus.CREATED).body(manager.registrarOpcionCatalogo(cmd));
                })
                .DELETE("/api/v1/catalogos/{id}", req -> {
                    Integer id = Integer.valueOf(req.pathVariable("id"));
                    boolean ok = manager.eliminarOpcionCatalogo(id);
                    return ok ? ServerResponse.noContent().build() : ServerResponse.notFound().build();
                })
                .GET("/api/v1/rendiciones", req -> {
                    String rol = req.param("rol").orElse(null);
                    String estado = req.param("estado").orElse(null);
                    return ServerResponse.ok().body(manager.consultarBandeja(rol, estado));
                })
                .GET("/api/v1/rendiciones/{id}", req -> {
                    Integer id = Integer.valueOf(req.pathVariable("id"));
                    return manager.buscarDetalle(id)
                            .map( r -> ServerResponse.ok().body(r))
                            .orElseGet(() -> ServerResponse.status(HttpStatus.NOT_FOUND)
                                    .body(Map.of("error", "NOT_FOUND", "message", "Carpeta TeqGastos no existe")));
                })
                .POST("/api/v1/rendiciones", req -> {
                    NuevaRendicionCmd cmd = req.body(NuevaRendicionCmd.class);
                    return ServerResponse.status(HttpStatus.CREATED).body(manager.registrarCarpeta(cmd));
                })
                .PUT("/api/v1/rendiciones/{id}", req -> {
                    Integer id = Integer.valueOf(req.pathVariable("id"));
                    EditarRendicionCmd cmd = req.body(EditarRendicionCmd.class);
                    return manager.editarCabecera(id, cmd)
                            .map(r -> ServerResponse.ok().body(r))
                            .orElseGet(() -> ServerResponse.status(HttpStatus.NOT_FOUND)
                                    .body(Map.of("error", "NOT_FOUND", "message", "Carpeta TeqGastos no existe")));
                })
                .PATCH("/api/v1/rendiciones/{id}/estado", req -> {
                    Integer id = Integer.valueOf(req.pathVariable("id"));
                    CambioEstadoCmd cmd = req.body(CambioEstadoCmd.class);
                    return manager.transicionarEstado(id, cmd)
                            .map(r -> ServerResponse.ok().body(r))
                            .orElseGet(() -> ServerResponse.status(HttpStatus.NOT_FOUND)
                                    .body(Map.of("error", "NOT_FOUND", "message", "Carpeta TeqGastos no existe")));
                })
                .DELETE("/api/v1/rendiciones/{id}", req -> {
                    Integer id = Integer.valueOf(req.pathVariable("id"));
                    boolean ok = manager.borrarCarpeta(id);
                    return ok ? ServerResponse.noContent().build() : ServerResponse.notFound().build();
                })
                .POST("/api/v1/rendiciones/{id}/gastos", req -> {
                    Integer id = Integer.valueOf(req.pathVariable("id"));
                    GastoPayload boleta = req.body(GastoPayload.class);
                    return manager.anexarBoleta(id, boleta)
                            .map(g -> ServerResponse.status(HttpStatus.CREATED).body(g))
                            .orElseGet(() -> ServerResponse.status(HttpStatus.NOT_FOUND)
                                    .body(Map.of("error", "NOT_FOUND", "message", "Carpeta TeqGastos no existe")));
                })
                .DELETE("/api/v1/rendiciones/{rendicionId}/gastos/{gastoId}", req -> {
                    Integer rId = Integer.valueOf(req.pathVariable("rendicionId"));
                    Integer gId = Integer.valueOf(req.pathVariable("gastoId"));
                    boolean ok = manager.quitarBoleta(rId, gId);
                    return ok ? ServerResponse.noContent().build() : ServerResponse.notFound().build();
                })
                .build();
    }
}
