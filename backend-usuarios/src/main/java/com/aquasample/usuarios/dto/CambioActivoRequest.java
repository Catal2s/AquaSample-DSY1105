package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Bloquear (false) o desbloquear (true) una cuenta (solo administrador). */
public record CambioActivoRequest(
        @Schema(example = "false")
        @NotNull(message = "El campo activo es obligatorio (true o false)")
        Boolean activo
) {
}
