package com.example.aquasample.model

/**
 * Usuario de la app. Los datos vienen del microservicio de usuarios; la clave nunca
 * se guarda en la app (solo viaja en el login).
 *
 * [id] es el código del backend (U1, U2...): es el mismo operadorId de las muestras.
 */
data class Usuario(
    val id: String,
    val nombre: String,
    val usuario: String,
    val rol: Rol,
    val correo: String = ""
) {
    companion object {
        /**
         * Operador del que solo se conoce el código (viene en la muestra). Los ViewModels
         * ponen el nombre completo con NombresOperadores; si no lo tienen, queda el código.
         */
        fun soloCodigo(codigo: String) = Usuario(id = codigo, nombre = codigo, usuario = "", rol = Rol.OPERADOR)
    }
}
