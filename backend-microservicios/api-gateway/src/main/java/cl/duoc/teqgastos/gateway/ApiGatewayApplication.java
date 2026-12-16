package cl.duoc.teqgastos.gateway;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

    @Bean
    public RestClient gatewayHttpClient() {
        return RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
    }

    @Bean
    public RouterFunction<ServerResponse> enrutadorTeqGastos(
            RestClient httpClient,
            @Value("${teqgastos.gateway.auth-url}") String authUrl,
            @Value("${teqgastos.gateway.rendiciones-url}") String rendicionesUrl,
            @Value("${teqgastos.gateway.teqruta-url}") String teqRutaUrl,
            @Value("${teqgastos.gateway.finanzas-url}") String finanzasUrl
    ) {
        return RouterFunctions.route()
                .GET("/api/v1/health", req -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("status", "UP");
                    body.put("service", "TeqGastos Spring Boot Gateway");
                    body.put("version", "1.0.0");
                    body.put("mode", "SPRING_BOOT_MICROSERVICES");
                    body.put("timestamp", System.currentTimeMillis());
                    return ServerResponse.ok().contentType(MediaType.APPLICATION_JSON).body(body);
                })
                .path("/api/v1/auth", b -> b
                        .GET("/**", req -> reenviar(httpClient, authUrl, req))
                        .POST("/**", req -> reenviar(httpClient, authUrl, req)))
                .path("/api/v1/catalogos", b -> b
                        .GET("", req -> reenviar(httpClient, rendicionesUrl, req))
                        .POST("", req -> reenviar(httpClient, rendicionesUrl, req))
                        .GET("/**", req -> reenviar(httpClient, rendicionesUrl, req))
                        .POST("/**", req -> reenviar(httpClient, rendicionesUrl, req))
                        .DELETE("/**", req -> reenviar(httpClient, rendicionesUrl, req)))
                .path("/api/v1/rendiciones", b -> b
                        .GET("", req -> reenviar(httpClient, rendicionesUrl, req))
                        .POST("", req -> reenviar(httpClient, rendicionesUrl, req))
                        .GET("/**", req -> reenviar(httpClient, rendicionesUrl, req))
                        .POST("/**", req -> reenviar(httpClient, rendicionesUrl, req))
                        .PUT("/**", req -> reenviar(httpClient, rendicionesUrl, req))
                        .PATCH("/**", req -> reenviar(httpClient, rendicionesUrl, req))
                        .DELETE("/**", req -> reenviar(httpClient, rendicionesUrl, req)))
                .path("/api/v1/teqruta", b -> b
                        .GET("/**", req -> reenviar(httpClient, teqRutaUrl, req))
                        .POST("/**", req -> reenviar(httpClient, teqRutaUrl, req)))
                .path("/api/v1/finanzas", b -> b
                        .GET("/**", req -> reenviar(httpClient, finanzasUrl, req))
                        .POST("/**", req -> reenviar(httpClient, finanzasUrl, req)))
                .build();
    }

    private ServerResponse reenviar(RestClient client, String baseDestino, ServerRequest incoming) throws IOException {
        HttpServletRequest raw = incoming.servletRequest();
        String path = raw.getRequestURI();
        String query = raw.getQueryString();
        String targetUri = baseDestino + path + (query != null && !query.isBlank() ? "?" + query : "");

        HttpMethod metodo = incoming.method();
        byte[] payload = StreamUtils.copyToByteArray(raw.getInputStream());

        try {
            RestClient.RequestBodySpec spec = client.method(metodo)
                    .uri(URI.create(targetUri))
                    .headers(h -> {
                        String auth = incoming.headers().firstHeader("Authorization");
                        if (auth != null) h.set("Authorization", auth);
                        String reqId = incoming.headers().firstHeader("X-Request-Id");
                        if (reqId != null) h.set("X-Request-Id", reqId);
                        h.set("Accept", MediaType.APPLICATION_JSON_VALUE);
                        if (payload.length > 0) {
                            h.setContentType(MediaType.APPLICATION_JSON);
                        }
                    });

            ResponseEntity<String> respuesta = (payload.length > 0 ? spec.body(payload) : spec)
                    .retrieve()
                    .toEntity(String.class);

            HttpStatusCode code = respuesta.getStatusCode();
            if (code.value() == 204 || respuesta.getBody() == null) {
                return ServerResponse.status(code).build();
            }
            return ServerResponse.status(code)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(respuesta.getBody());
        } catch (RestClientResponseException ex) {
            String errorBody = ex.getResponseBodyAsString();
            return ServerResponse.status(ex.getStatusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(errorBody == null || errorBody.isBlank()
                            ? Map.of("error", "UPSTREAM_ERROR", "message", ex.getStatusText())
                            : errorBody);
        } catch (Exception ex) {
            return ServerResponse.status(503)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("error", "SERVICE_UNAVAILABLE",
                            "message", "Microservicio destino no disponible en " + baseDestino));
        }
    }
}
