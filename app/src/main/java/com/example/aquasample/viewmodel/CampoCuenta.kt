package com.example.aquasample.viewmodel

import com.example.aquasample.data.ResultadoUsuarios

/**
 * Campos de los formularios de cuentas. La pantalla muestra `errores[campo]` debajo de cada uno.
 * [nombresBackend] son los nombres que usa el servidor en sus errores 400 ("clave: ...").
 */
enum class CampoCuenta(vararg val nombresBackend: String) {
    NOMBRE_USUARIO("nombreUsuario"),
    NOMBRE_COMPLETO("nombreCompleto"),
    CORREO("correo"),
    /** La clave nueva: "clave" en el registro y "nuevaClave" al restablecer o cambiarla. */
    CLAVE("clave", "nuevaClave"),
    /** Repetir la clave: solo se valida en la app. */
    CONFIRMACION,
    CODIGO("codigo"),
    CLAVE_ACTUAL("claveActual");

    companion object {
        fun desde(nombreBackend: String): CampoCuenta? = entries.find { nombreBackend in it.nombresBackend }
    }
}

/** Junta los errores de validación local: los null (campo válido) se descartan. */
internal fun erroresDe(vararg validaciones: Pair<CampoCuenta, String?>): Map<CampoCuenta, String> =
    validaciones.mapNotNull { (campo, mensaje) -> mensaje?.let { campo to it } }.toMap()

/** Errores de un Fallo repartidos en los campos del formulario y un mensaje general. */
internal data class ErroresFormulario(val porCampo: Map<CampoCuenta, String>, val general: String?)

/**
 * Reparte los mensajes del backend: los "campo: mensaje" van bajo su campo si el formulario
 * lo tiene. El resto (mensajes sin campo, o de un campo que no está en pantalla) queda como
 * mensaje general, así ningún mensaje se pierde.
 */
internal fun ResultadoUsuarios.Fallo.repartir(campos: Set<CampoCuenta>): ErroresFormulario {
    val porCampo = mutableMapOf<CampoCuenta, MutableList<String>>()
    val generales = mutableListOf<String>()
    for (m in mensajes) {
        val separado = ResultadoUsuarios.Fallo.separarCampo(m)
        val campo = separado?.let { CampoCuenta.desde(it.first) }?.takeIf { it in campos }
        if (separado != null && campo != null) {
            porCampo.getOrPut(campo) { mutableListOf() }.add(separado.second)
        } else {
            generales.add(m)
        }
    }
    return ErroresFormulario(
        porCampo = porCampo.mapValues { it.value.joinToString("\n") },
        general = generales.joinToString("\n").ifBlank { null }
    )
}
