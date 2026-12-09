package com.aquasample.usuarios.model;

/**
 * Acciones que se pueden permitir o negar a un rol.
 * Cada subclase de PerfilRol decide cuales tiene.
 */
public enum Accion {
    REGISTRAR_MUESTRA("registrar muestras"),
    REVISAR_MUESTRA("revisar muestras"),
    ELIMINAR_MUESTRA("eliminar muestras"),
    CONSULTAR_HISTORIAL("consultar el historial"),
    EXPORTAR("exportar reportes"),
    GESTIONAR_USUARIOS("gestionar usuarios"),
    /** Ver y editar el propio perfil: la tienen todos los roles (se hereda de PerfilRol). */
    EDITAR_PERFIL("ver y editar su perfil");

    private final String descripcion;

    Accion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }
}
