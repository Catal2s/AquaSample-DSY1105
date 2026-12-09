package com.aquasample.usuarios.model;

import java.util.EnumSet;
import java.util.Set;

/** Registra las muestras en terreno y consulta su historial. */
public final class Operador extends PerfilRol {

    @Override
    public Rol rol() {
        return Rol.OPERADOR;
    }

    @Override
    public String nombre() {
        return "Operador de muestreo";
    }

    @Override
    public String descripcion() {
        return "Registra las muestras en terreno y corrige las observadas";
    }

    @Override
    public String pantallaInicial() {
        return "inicio";
    }

    @Override
    protected Set<Accion> permisosPropios() {
        return EnumSet.of(Accion.REGISTRAR_MUESTRA, Accion.CONSULTAR_HISTORIAL);
    }
}
