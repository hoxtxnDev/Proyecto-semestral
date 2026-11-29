package cl.duoc.teqgastos.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequestDto(
            @JsonProperty("email") String email,
            @JsonProperty("password") String password
    ) {}

    public record UsuarioDto(
            @JsonProperty("id") Integer id,
            @JsonProperty("nombre") String nombre,
            @JsonProperty("email") String email,
            @JsonProperty("rol") String rol,
            @JsonProperty("centro_costo_autorizado") String centroCostoAutorizado
    ) {}

    public record LoginResponseDto(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("token_type") String tokenType,
            @JsonProperty("expires_in") long expiresIn,
            @JsonProperty("usuario") UsuarioDto usuario
    ) {}

    public record CrearUsuarioRequestDto(
            @JsonProperty("nombre") String nombre,
            @JsonProperty("email") String email,
            @JsonProperty("password") String password,
            @JsonProperty("rol") String rol,
            @JsonProperty("centro_costo_autorizado") String centroCostoAutorizado
    ) {}

    public record ErrorResponseDto(
            @JsonProperty("error") String error,
            @JsonProperty("message") String message
    ) {}
}
