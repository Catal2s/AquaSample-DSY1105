package com.aquasample.usuarios.dto;

import com.aquasample.usuarios.model.Accion;
import com.aquasample.usuarios.model.PerfilRol;
import com.aquasample.usuarios.model.Rol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** Un rol con lo que puede hacer. Se arma desde la referencia abstracta PerfilRol. */
public record RolResponse(
        @Schema(example = "SUPERVISOR") Rol rol,
        @Schema(example = "Supervisor tecnico") String nombre,
        String descripcion,
        @Schema(example = "bandeja") String pantallaInicial,
        List<Accion> permisos
) {
    public static RolResponse desde(PerfilRol perfil) {
        return new RolResponse(perfil.rol(), perfil.nombre(), perfil.descripcion(),
                perfil.pantallaInicial(), List.copyOf(perfil.permisos()));
    }
}
