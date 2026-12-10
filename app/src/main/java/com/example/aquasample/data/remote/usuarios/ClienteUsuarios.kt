package com.example.aquasample.data.remote.usuarios

import com.example.aquasample.BuildConfig
import com.example.aquasample.data.sesion.SesionRepository
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Cliente del microservicio de usuarios, separado del de muestras y del de Open-Meteo.
 * La URL viene de local.properties (usuarios.url).
 */
object ClienteUsuarios {

    /** El token se lee de la sesión en cada solicitud. */
    val api: UsuariosApi by lazy {
        crear(BuildConfig.USUARIOS_URL) { SesionRepository.instancia.tokenActual }
    }

    /** Arma el cliente. Las pruebas lo usan con un servidor falso (MockWebServer). */
    fun crear(urlBase: String, tokenActual: () -> String?): UsuariosApi {
        val http = OkHttpClient.Builder()
            .addInterceptor(InterceptorToken(tokenActual))
            // Tiempos cortos: si el servicio está apagado, el login avisa pronto.
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(urlBase)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(UsuariosApi::class.java)
    }
}
