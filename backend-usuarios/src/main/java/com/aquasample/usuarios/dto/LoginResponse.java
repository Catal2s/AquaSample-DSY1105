package com.aquasample.usuarios.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** Respuesta del login: el token para el header Authorization y los datos del usuario. */
@Schema(description = "Token JWT y datos del usuario que inicio sesion")
public record LoginResponse(
        @Schema(description = "Se envia como Authorization: Bearer <token>") String token,
        @Schema(example = "Bearer") String tipo,
        @Schema(example = "2026-12-09T18:30:00", description = "Cuando vence el token (8 horas)")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime expiraEn,
        UsuarioResponse usuario
) {
}
