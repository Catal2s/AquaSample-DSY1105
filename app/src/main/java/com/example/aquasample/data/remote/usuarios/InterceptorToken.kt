package com.example.aquasample.data.remote.usuarios

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Agrega `Authorization: Bearer <token>` a cada solicitud cuando hay una sesión iniciada.
 *
 * El token se pide en cada llamada (no se copia al crear el cliente), así que después
 * del login o de cerrar sesión la siguiente solicitud ya usa el valor nuevo.
 * Si la solicitud ya trae Authorization, no se toca.
 */
class InterceptorToken(private val tokenActual: () -> String?) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenActual()
        if (token.isNullOrBlank() || original.header(ENCABEZADO) != null) {
            return chain.proceed(original)
        }
        val conToken = original.newBuilder()
            .header(ENCABEZADO, "Bearer $token")
            .build()
        return chain.proceed(conToken)
    }

    private companion object {
        const val ENCABEZADO = "Authorization"
    }
}
