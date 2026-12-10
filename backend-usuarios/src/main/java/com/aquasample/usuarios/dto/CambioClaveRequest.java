package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cambio de clave estando con sesion: exige la clave actual. */
public record CambioClaveRequest(
        @Schema(example = "1234")
        @NotBlank(message = "La clave actual es obligatoria")
        @Size(max = 64, message = "La clave actual no puede superar 64 caracteres")
        String claveActual,

        @Schema(example = "NuevaClave2026")
        @ClaveSegura
        String nuevaClave
) {
}
