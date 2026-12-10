package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos del perfil que el propio usuario puede cambiar. */
public record PerfilRequest(
        @Schema(example = "Operador Demo 01")
        @NotBlank(message = "El nombre completo es obligatorio")
        @Size(min = 3, max = 80, message = "El nombre completo debe tener entre 3 y 80 caracteres")
        String nombreCompleto,

        @Schema(example = "operador1@aquasample.test")
        @NotBlank(message = "El correo es obligatorio")
        @Size(max = 120, message = "El correo no puede superar 120 caracteres")
        @Email(regexp = ".+@.+\\..+", message = "El correo no tiene un formato valido")
        String correo
) {
}
