package com.aquasample.usuarios.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Respuesta de la recuperacion. Es la misma exista o no el correo.
 * El campo codigo solo aparece en modo demostracion (app.recuperacion.mostrar-codigo=true)
 * y solo si la cuenta existe y esta activa: no hay envio de correos real.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecuperarResponse(
        @Schema(example = "Si el correo esta registrado, se genero un codigo de recuperacion valido por 15 minutos")
        String mensaje,
        @Schema(example = "15") int minutosVigencia,
        @Schema(example = "483920", description = "Solo en modo demostracion") String codigo
) {
}
