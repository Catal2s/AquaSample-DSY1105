package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Correo, codigo recibido y la nueva clave. */
public record RestablecerRequest(
        @Schema(example = "operador1@aquasample.test")
        @NotBlank(message = "El correo es obligatorio")
        @Size(max = 120, message = "El correo no puede superar 120 caracteres")
        @Email(regexp = ".+@.+\\..+", message = "El correo no tiene un formato valido")
        String correo,

        @Schema(example = "483920")
        @NotBlank(message = "El codigo es obligatorio")
        @Pattern(regexp = "\\d{6}", message = "El codigo debe tener 6 digitos")
        String codigo,

        @Schema(example = "NuevaClave2026")
        @ClaveSegura
        String nuevaClave
) {
}
