package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos para crear una cuenta nueva. El rol no viene aqui: siempre parte como OPERADOR. */
@Schema(description = "Datos para crear una cuenta (queda como OPERADOR)")
public record RegistroRequest(
        @Schema(example = "operador3", description = "3 a 30 caracteres: letras, numeros, punto, guion o guion bajo")
        @NotBlank(message = "El nombre de usuario es obligatorio")
        @Size(min = 3, max = 30, message = "El nombre de usuario debe tener entre 3 y 30 caracteres")
        @Pattern(regexp = "[A-Za-z0-9._-]*", message = "El nombre de usuario solo puede tener letras, numeros, punto, guion y guion bajo, sin espacios")
        String nombreUsuario,

        @Schema(example = "Operador Demo 03")
        @NotBlank(message = "El nombre completo es obligatorio")
        @Size(min = 3, max = 80, message = "El nombre completo debe tener entre 3 y 80 caracteres")
        String nombreCompleto,

        @Schema(example = "operador3@aquasample.test")
        @NotBlank(message = "El correo es obligatorio")
        @Size(max = 120, message = "El correo no puede superar 120 caracteres")
        @Email(regexp = ".+@.+\\..+", message = "El correo no tiene un formato valido")
        String correo,

        @Schema(example = "Clave2026", description = "8 a 64 caracteres, al menos una letra y un numero")
        @ClaveSegura
        String clave
) {
}
