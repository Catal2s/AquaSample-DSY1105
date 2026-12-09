package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Inicio de sesion con nombre de usuario o correo. */
@Schema(description = "Credenciales: nombre de usuario o correo, y clave")
public record LoginRequest(
        @Schema(example = "admin1", description = "Nombre de usuario o correo")
        @NotBlank(message = "El usuario o correo es obligatorio")
        @Size(max = 120, message = "El usuario o correo no puede superar 120 caracteres")
        String usuario,

        @Schema(example = "1234")
        @NotBlank(message = "La clave es obligatoria")
        @Size(max = 64, message = "La clave no puede superar 64 caracteres")
        String clave
) {
}
