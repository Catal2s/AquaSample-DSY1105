package com.example.aquasample.ui.navigation

import com.example.aquasample.model.Rol

/**
 * Rutas del NavHost.
 * Operador: Login → Inicio → Nueva muestra → Conteo → Resumen.
 * Supervisor: Login → Bandeja de revisión.
 * Analista: Login → Dashboard (solo consulta).
 * Administrador: Login → Administración (por ahora Historial, ver [inicioDe]).
 * Todos: Historial, Dashboard y Detalle de una muestra.
 */
object Rutas {
    const val LOGIN = "login"
    const val INICIO = "inicio"
    const val NUEVA_MUESTRA = "nueva_muestra"
    const val CONTEO = "conteo"
    const val RESUMEN = "resumen"
    const val HISTORIAL = "historial"
    const val BANDEJA = "bandeja"
    const val DASHBOARD = "dashboard"
    /** Gestión de usuarios del administrador. La pantalla la hace Daniel (fase 2). */
    const val ADMINISTRACION = "administracion"

    // Pantallas de cuentas (las hace Daniel). Sus ViewModels ya están listos:
    // ver "Para las pantallas (Daniel)" en docs/API_USUARIOS.md.
    const val REGISTRO = "registro"
    const val RECUPERAR_CLAVE = "recuperar_clave"
    const val RESTABLECER_CLAVE = "restablecer_clave"
    const val PERFIL = "perfil"

    /** El detalle recibe el id de la muestra en la ruta, por ejemplo "detalle/3". */
    const val ARG_ID_MUESTRA = "idMuestra"
    const val DETALLE = "detalle/{$ARG_ID_MUESTRA}"

    fun detalle(idMuestra: Int) = "detalle/$idMuestra"

    /**
     * Pantalla de inicio según el rol. Cada perfil la define (polimorfismo): el operador
     * parte en Inicio, el supervisor en su Bandeja y el analista en el Dashboard.
     * Sin sesión se usa Inicio.
     */
    fun inicioDe(rol: Rol?): String {
        val ruta = rol?.perfil?.pantallaInicial ?: INICIO
        // TEMPORAL: la pantalla de Administración aún no existe (la hace Daniel), así que
        // el administrador parte en Historial. Cuando esté en el NavHost, borrar este if.
        if (ruta == ADMINISTRACION) return HISTORIAL
        return ruta
    }

    /** Pantallas que forman parte del registro de una muestra. */
    val FLUJO_MUESTRA = setOf(NUEVA_MUESTRA, CONTEO, RESUMEN)
}
