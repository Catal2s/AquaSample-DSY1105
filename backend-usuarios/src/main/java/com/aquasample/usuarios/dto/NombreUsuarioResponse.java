package com.aquasample.usuarios.dto;

import com.aquasample.usuarios.model.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Solo el codigo y el nombre para mostrar quien registro cada muestra.
 * A proposito no trae correo, rol, estado ni nada de la cuenta.
 */
@Schema(description = "Codigo y nombre completo de un usuario")
public record NombreUsuarioResponse(
        @Schema(example = "U1", description = "Es el operadorId de las muestras") String codigo,
        @Schema(example = "Operador Demo 01") String nombreCompleto
) {
    public static NombreUsuarioResponse desde(Usuario u) {
        return new NombreUsuarioResponse(u.getCodigo(), u.getNombreCompleto());
    }
}
