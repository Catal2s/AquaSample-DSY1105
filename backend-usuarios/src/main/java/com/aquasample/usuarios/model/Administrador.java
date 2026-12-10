package com.aquasample.usuarios.model;

import java.util.EnumSet;
import java.util.Set;

/** Gestiona las cuentas: lista usuarios, cambia roles, bloquea y elimina. */
public final class Administrador extends PerfilRol {

    @Override
    public Rol rol() {
        return Rol.ADMINISTRADOR;
    }

    @Override
    public String nombre() {
        return "Administrador";
    }

    @Override
    public String descripcion() {
        return "Gestiona las cuentas y los permisos de los usuarios";
    }

    @Override
    public String pantallaInicial() {
        return "administracion";
    }

    @Override
    protected Set<Accion> permisosPropios() {
        return EnumSet.of(Accion.GESTIONAR_USUARIOS, Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR);
    }
}
