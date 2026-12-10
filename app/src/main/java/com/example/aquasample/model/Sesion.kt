package com.example.aquasample.model

/**
 * Sesión iniciada contra el microservicio de usuarios.
 *
 * @property token JWT que viaja en el header Authorization.
 * @property expiraEn vencimiento tal como lo envía el servidor, en UTC con Z (2026-12-10T06:59:20Z).
 * @property venceEnMillis el mismo vencimiento en milisegundos (de [expiraEn]), para
 *   compararlo con el reloj del teléfono sin problemas de zona horaria.
 */
data class Sesion(
    val token: String,
    val expiraEn: String,
    val venceEnMillis: Long,
    val usuario: Usuario
) {
    fun vigente(ahoraMillis: Long): Boolean = ahoraMillis < venceEnMillis
}
