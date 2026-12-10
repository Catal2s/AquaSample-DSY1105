package com.aquasample.usuarios.model;

import java.util.EnumSet;
import java.util.Set;

/** Solo consulta: historial, dashboard y reportes. No crea ni modifica muestras. */
public final class Analista extends PerfilRol {

    @Override
    public Rol rol() {
        return Rol.ANALISTA;
    }

    @Override
    public String nombre() {
        return "Analista de datos";
    }

    @Override
    public String descripcion() {
        return "Consulta el historial, el dashboard y exporta reportes";
    }

    @Override
    public String pantallaInicial() {
        return "dashboard";
    }

    @Override
    protected Set<Accion> permisosPropios() {
        return EnumSet.of(Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR);
    }
}
