package com.example.aquasample.ui.navigation

import com.example.aquasample.model.Rol

/**
 * Rutas del NavHost.
 * Operador: Login → Inicio → Nueva muestra → Conteo → Resumen.
 * Supervisor: Login → Bandeja de revisión.
 * Analista: Login → Dashboard (solo consulta).
 * Administrador: Login → Administración.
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
    const val ADMINISTRACION = "administracion"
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
    fun inicioDe(rol: Rol?): String = rol?.perfil?.pantallaInicial ?: INICIO

    /** Pantallas que forman parte del registro de una muestra. */
    val FLUJO_MUESTRA = setOf(NUEVA_MUESTRA, CONTEO, RESUMEN)
}
