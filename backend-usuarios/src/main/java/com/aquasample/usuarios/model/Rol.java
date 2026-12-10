package com.aquasample.usuarios.model;

/**
 * Valor del rol que se guarda en la base y viaja en el token.
 * Cada valor trae su objeto PerfilRol, asi el resto del codigo pasa del enum
 * al comportamiento sin usar if ni switch.
 */
public enum Rol {
    OPERADOR(new Operador()),
    SUPERVISOR(new Supervisor()),
    ANALISTA(new Analista()),
    ADMINISTRADOR(new Administrador());

    private final PerfilRol perfil;

    Rol(PerfilRol perfil) {
        this.perfil = perfil;
    }

    public PerfilRol perfil() {
        return perfil;
    }
}
