package com.aquasample.usuarios.model;

import java.util.EnumSet;
import java.util.Set;

/** Revisa las muestras (valida u observa) y puede eliminarlas. */
public final class Supervisor extends PerfilRol {

    @Override
    public Rol rol() {
        return Rol.SUPERVISOR;
    }

    @Override
    public String nombre() {
        return "Supervisor tecnico";
    }

    @Override
    public String descripcion() {
        return "Revisa las muestras: las valida, las observa o las elimina";
    }

    @Override
    public String pantallaInicial() {
        return "bandeja";
    }

    @Override
    protected Set<Accion> permisosPropios() {
        return EnumSet.of(Accion.REVISAR_MUESTRA, Accion.ELIMINAR_MUESTRA,
                Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR);
    }
}
