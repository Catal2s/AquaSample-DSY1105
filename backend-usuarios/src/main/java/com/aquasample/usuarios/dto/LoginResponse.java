package com.aquasample.usuarios.dto;

import com.aquasample.usuarios.util.Fechas;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** Respuesta del login: el token para el header Authorization y los datos del usuario. */
@Schema(description = "Token JWT y datos del usuario que inicio sesion")
public record LoginResponse(
        @Schema(description = "Se envia como Authorization: Bearer <token>") String token,
        @Schema(example = "Bearer") String tipo,
        @Schema(type = "string", example = "2026-12-10T06:59:20Z", description = "Cuando vence el token (8 horas), en UTC")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Fechas.FORMATO_JSON, timezone = "UTC") Instant expiraEn,
        UsuarioResponse usuario
) {
}
