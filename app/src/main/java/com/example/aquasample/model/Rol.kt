package com.example.aquasample.model

/**
 * Roles del sistema. El nombre (OPERADOR, SUPERVISOR...) es el mismo que usa el backend.
 * Cada rol tiene su [perfil], que dice qué puede hacer (ver [PerfilRol]).
 */
enum class Rol(val etiqueta: String, val perfil: PerfilRol) {
    OPERADOR("Operador de muestreo", PerfilRol.Operador),
    SUPERVISOR("Supervisor técnico", PerfilRol.Supervisor),
    ANALISTA("Analista de datos", PerfilRol.Analista),
    ADMINISTRADOR("Administrador", PerfilRol.Administrador);

    companion object {
        /** Rol a partir del texto del backend ("SUPERVISOR"). null si no se reconoce. */
        fun desde(nombre: String?): Rol? = entries.find { it.name == nombre?.trim()?.uppercase() }
    }
}
