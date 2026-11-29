package cl.duoc.teqgastos.teqruta;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

@SpringBootApplication
@EnableJpaRepositories(considerNestedRepositories = true)
public class TeqRutaServiceApplication {

    private final AtomicInteger folioSeq = new AtomicInteger(6100);

    public static void main(String[] args) {
        SpringApplication.run(TeqRutaServiceApplication.class, args);
    }

    public record TrasladoPayload(
            @JsonProperty("codigo_ruta") String codigoRuta,
            @JsonProperty("origen") String origen,
            @JsonProperty("destino") String destino,
            @JsonProperty("distancia_km") Double distanciaKm,
            @JsonProperty("peaje_clp") Double peajeClp,
            @JsonProperty("combustible_clp") Double combustibleClp,
            @JsonProperty("rut_peaje") String rutPeaje,
            @JsonProperty("rut_combustible") String rutCombustible,
            @JsonProperty("folio_peaje") String folioPeaje,
            @JsonProperty("folio_combustible") String folioCombustible,
            @JsonProperty("latitud") Double latitud,
            @JsonProperty("longitud") Double longitud,
            @JsonProperty("direccion_gps") String direccionGps,
            @JsonProperty("timestamp_millis") Long timestampMillis
    ) {}

    @Entity
    @Table(name = "traslados_biobio")
    public static class TrasladoJpaEntity {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;
        @Column(nullable = false)
        private Integer tecnicoId;
        @Column(nullable = false)
        private String origen;
        @Column(nullable = false)
        private String destino;
        private Double distanciaKm;
        private Double peajeClp;
        private Double combustibleClp;
        private Double latitud;
        private Double longitud;
        private String direccionGps;

        public TrasladoJpaEntity() {}

        public TrasladoJpaEntity(Integer tecnicoId, String origen, String destino, Double distanciaKm,
                                 Double peajeClp, Double combustibleClp, Double latitud, Double longitud, String direccionGps) {
            this.tecnicoId = tecnicoId;
            this.origen = origen;
            this.destino = destino;
            this.distanciaKm = distanciaKm;
            this.peajeClp = peajeClp;
            this.combustibleClp = combustibleClp;
            this.latitud = latitud;
            this.longitud = longitud;
            this.direccionGps = direccionGps;
        }

        public Long getId() { return id; }
        public Integer getTecnicoId() { return tecnicoId; }
        public String getOrigen() { return origen; }
        public String getDestino() { return destino; }
        public Double getDistanciaKm() { return distanciaKm; }
        public Double getPeajeClp() { return peajeClp; }
        public Double getCombustibleClp() { return combustibleClp; }
        public Double getLatitud() { return latitud; }
        public Double getLongitud() { return longitud; }
        public String getDireccionGps() { return direccionGps; }
    }

    @Repository
    public interface TrasladoRepo extends JpaRepository<TrasladoJpaEntity, Long> {
        List<TrasladoJpaEntity> findByTecnicoIdOrderByIdDesc(Integer tecnicoId);
    }

    @Bean
    CommandLineRunner inicializarRutasBiobio(TrasladoRepo repo) {
        return args -> {
            if (repo.count() == 0) {
                repo.saveAll(List.of(
                        new TrasladoJpaEntity(1, "Base TEQMED Concepción", "Hospital Las Higueras, Talcahuano",
                                34.8, 4800.0, 22500.0, -36.8270, -73.0503, "Autopista Concepción - Talcahuano, Biobío"),
                        new TrasladoJpaEntity(1, "Base TEQMED Concepción", "Hospital Regional Guillermo Grant Benavente",
                                18.4, 3200.0, 14900.0, -36.8290, -73.0401, "Av. Roosevelt, Concepción")
                ));
            }
        };
    }

    @Bean
    public RouterFunction<ServerResponse> endpointsTeqRuta(TrasladoRepo repo) {
        return RouterFunctions.route()
                .GET("/api/v1/teqruta/health", req -> ServerResponse.ok().body(Map.of(
                        "status", "UP", "service", "teqruta-service", "mode", "SPRING_BOOT"
                )))
                .GET("/api/v1/teqruta/traslados", req -> ServerResponse.ok().body(repo.findAll()))
                .GET("/api/v1/teqruta/traslados/ultimo", req -> {
                    Integer tecnicoId = req.param("tecnicoId").map(Integer::valueOf).orElse(1);
                    List<TrasladoJpaEntity> rutas = repo.findByTecnicoIdOrderByIdDesc(tecnicoId);
                    TrasladoJpaEntity base = rutas.isEmpty() ? repo.findAll().get(0) : rutas.get(0);
                    int seq = folioSeq.incrementAndGet();
                    TrasladoPayload payload = new TrasladoPayload(
                            "TEQRUTA-SB-" + seq,
                            base.getOrigen(),
                            base.getDestino(),
                            base.getDistanciaKm(),
                            base.getPeajeClp(),
                            base.getCombustibleClp(),
                            "76.543.210-K",
                            "99.520.000-7",
                            "80" + seq,
                            "90" + seq,
                            base.getLatitud(),
                            base.getLongitud(),
                            base.getDireccionGps(),
                            System.currentTimeMillis()
                    );
                    return ServerResponse.ok().body(payload);
                })
                .POST("/api/v1/teqruta/traslados", req -> {
                    TrasladoPayload in = req.body(TrasladoPayload.class);
                    TrasladoJpaEntity guardada = repo.save(new TrasladoJpaEntity(
                            1, in.origen(), in.destino(), in.distanciaKm(),
                            in.peajeClp(), in.combustibleClp(), in.latitud(), in.longitud(), in.direccionGps()
                    ));
                    return ServerResponse.status(HttpStatus.CREATED).body(guardada);
                })
                .build();
    }
}
