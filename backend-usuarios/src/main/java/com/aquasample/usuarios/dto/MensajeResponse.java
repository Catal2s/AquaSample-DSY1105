package com.aquasample.usuarios.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Respuesta simple con un mensaje para mostrar en la app. */
public record MensajeResponse(
        @Schema(example = "La clave se cambio correctamente") String mensaje
) {
}
