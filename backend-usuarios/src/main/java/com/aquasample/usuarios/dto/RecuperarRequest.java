package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Correo de la cuenta que quiere recuperar su clave. */
public record RecuperarRequest(
        @Schema(example = "operador1@aquasample.test")
        @NotBlank(message = "El correo es obligatorio")
        @Size(max = 120, message = "El correo no puede superar 120 caracteres")
        @Email(regexp = ".+@.+\\..+", message = "El correo no tiene un formato valido")
        String correo
) {
}
