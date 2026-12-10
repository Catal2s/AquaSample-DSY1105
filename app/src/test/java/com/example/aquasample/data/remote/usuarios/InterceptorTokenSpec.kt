package com.example.aquasample.data.remote.usuarios

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

/** El interceptor agrega el token solo cuando hay sesión, y lee siempre el valor actual. */
class InterceptorTokenSpec : StringSpec({

    fun conServidor(prueba: (MockWebServer) -> Unit) {
        val servidor = MockWebServer()
        servidor.start()
        try {
            prueba(servidor)
        } finally {
            servidor.shutdown()
        }
    }

    fun pedir(servidor: MockWebServer, token: () -> String?, autorizacion: String? = null) {
        servidor.enqueue(MockResponse().setResponseCode(200))
        val cliente = OkHttpClient.Builder().addInterceptor(InterceptorToken(token)).build()
        val solicitud = Request.Builder().url(servidor.url("/api/usuarios/me"))
            .apply { if (autorizacion != null) header("Authorization", autorizacion) }
            .build()
        cliente.newCall(solicitud).execute().close()
    }

    "con sesión agrega Authorization: Bearer <token>" {
        conServidor { servidor ->
            pedir(servidor, { "abc.def.ghi" })
            servidor.takeRequest().getHeader("Authorization") shouldBe "Bearer abc.def.ghi"
        }
    }

    "sin sesión no agrega el header" {
        conServidor { servidor ->
            pedir(servidor, { null })
            servidor.takeRequest().getHeader("Authorization").shouldBeNull()
            pedir(servidor, { "  " })
            servidor.takeRequest().getHeader("Authorization").shouldBeNull()
        }
    }

    "lee el token en cada solicitud: después de cerrar sesión ya no lo envía" {
        conServidor { servidor ->
            var token: String? = "t1"
            pedir(servidor, { token })
            servidor.takeRequest().getHeader("Authorization") shouldBe "Bearer t1"

            token = null
            pedir(servidor, { token })
            servidor.takeRequest().getHeader("Authorization").shouldBeNull()
        }
    }

    "no reemplaza un Authorization que ya venga en la solicitud" {
        conServidor { servidor ->
            pedir(servidor, { "de-la-sesion" }, autorizacion = "Bearer otro")
            servidor.takeRequest().getHeader("Authorization") shouldBe "Bearer otro"
        }
    }
})
