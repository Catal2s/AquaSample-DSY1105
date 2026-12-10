package com.aquasample.usuarios.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Clase base (abstracta y sellada) de los cuatro roles.
 *
 * Herencia: todas las subclases heredan puede(), permisos() y el permiso comun EDITAR_PERFIL.
 * Polimorfismo: cada subclase sobrescribe permisosPropios(), pantallaInicial() y descripcion().
 * El servicio solo conoce PerfilRol y llama perfil.puede(accion): nunca pregunta "si es tal rol".
 */
public abstract sealed class PerfilRol permits Operador, Supervisor, Analista, Administrador {

    /** El valor del enum que se guarda en la base y viaja en el token. */
    public abstract Rol rol();

    /** Nombre para mostrar en la app. */
    public abstract String nombre();

    public abstract String descripcion();

    /** Ruta de la app donde parte el usuario despues del login. */
    public abstract String pantallaInicial();

    /** Lo que solo este rol puede hacer. Cada subclase lo define a su manera. */
    protected abstract Set<Accion> permisosPropios();

    /** Permisos que comparten todos los roles por el solo hecho de ser usuarios. */
    protected Set<Accion> permisosComunes() {
        return EnumSet.of(Accion.EDITAR_PERFIL);
    }

    /** Permisos completos = comunes (heredados) + propios (polimorficos). */
    public final Set<Accion> permisos() {
        Set<Accion> todos = EnumSet.noneOf(Accion.class);
        todos.addAll(permisosComunes());
        todos.addAll(permisosPropios());
        return Collections.unmodifiableSet(todos);
    }

    public boolean puede(Accion accion) {
        return permisos().contains(accion);
    }
}
