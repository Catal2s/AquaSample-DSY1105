package com.aquasample.usuarios.dto;

import com.aquasample.usuarios.model.Accion;
import com.aquasample.usuarios.model.PerfilRol;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.util.Fechas;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/** Datos publicos de un usuario. Nunca incluye la clave ni su hash. */
@Schema(description = "Usuario con su rol, permisos y pantalla inicial")
public record UsuarioResponse(
        @Schema(example = "5") Long id,
        @Schema(example = "U5", description = "Codigo usado como operadorId en las muestras") String codigo,
        @Schema(example = "admin1") String nombreUsuario,
        @Schema(example = "Administrador Demo") String nombreCompleto,
        @Schema(example = "admin1@aquasample.test") String correo,
        @Schema(example = "ADMINISTRADOR") Rol rol,
        @Schema(example = "Administrador") String rolNombre,
        @Schema(example = "true") boolean activo,
        List<Accion> permisos,
        @Schema(example = "administracion") String pantallaInicial,
        @Schema(type = "string", example = "2026-12-09T22:58:55Z", description = "En UTC")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Fechas.FORMATO_JSON, timezone = "UTC") Instant creadoEn,
        @Schema(type = "string", example = "2026-12-09T22:58:55Z", description = "En UTC")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = Fechas.FORMATO_JSON, timezone = "UTC") Instant actualizadoEn
) {
    public static UsuarioResponse desde(Usuario u) {
        PerfilRol perfil = u.getPerfil();
        return new UsuarioResponse(u.getId(), u.getCodigo(), u.getNombreUsuario(), u.getNombreCompleto(),
                u.getCorreo(), u.getRol(), perfil.nombre(), u.isActivo(), List.copyOf(perfil.permisos()),
                perfil.pantallaInicial(), Fechas.instante(u.getCreadoEn()), Fechas.instante(u.getActualizadoEn()));
    }
}
