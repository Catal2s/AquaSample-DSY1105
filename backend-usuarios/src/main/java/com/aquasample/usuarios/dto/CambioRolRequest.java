package com.aquasample.usuarios.dto;

import com.aquasample.usuarios.model.Rol;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Nuevo rol de un usuario (solo administrador). */
public record CambioRolRequest(
        @Schema(example = "SUPERVISOR")
        @NotNull(message = "El rol es obligatorio: OPERADOR, SUPERVISOR, ANALISTA o ADMINISTRADOR")
        Rol rol
) {
}
