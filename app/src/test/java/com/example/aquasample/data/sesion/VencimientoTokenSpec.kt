package com.example.aquasample.data.sesion

import com.example.aquasample.data.sesion.DatosSesionPrueba.EXP_SEGUNDOS
import com.example.aquasample.data.sesion.DatosSesionPrueba.jwt
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.util.TimeZone

/** El vencimiento sale del exp del token, que no depende de la zona horaria del teléfono. */
class VencimientoTokenSpec : StringSpec({

    "lee el exp del token en milisegundos" {
        VencimientoToken.desdeToken(jwt()) shouldBe EXP_SEGUNDOS * 1000
    }

    "el exp del token tiene prioridad sobre expiraEn" {
        VencimientoToken.calcular(jwt(), "2000-01-01T00:00:00", ahoraMillis = 0) shouldBe EXP_SEGUNDOS * 1000
    }

    "un token que no es JWT o sin exp no se puede leer" {
        VencimientoToken.desdeToken("no-es-un-jwt").shouldBeNull()
        VencimientoToken.desdeToken("a.%%%.c").shouldBeNull()
        VencimientoToken.desdeToken(jwt(payload = """{"sub":"1"}""")).shouldBeNull()
        VencimientoToken.desdeToken(jwt(payload = "no es json")).shouldBeNull()
    }

    "si el token no sirve usa expiraEn con la zona del teléfono" {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            VencimientoToken.calcular("opaco", "2026-12-10T06:59:20", ahoraMillis = 0) shouldBe EXP_SEGUNDOS * 1000
        } finally {
            TimeZone.setDefault(original)
        }
    }

    "sin token ni fecha válidos asume las 8 horas del contrato" {
        VencimientoToken.desdeFechaLocal("mañana").shouldBeNull()
        VencimientoToken.calcular("opaco", "mañana", ahoraMillis = 1_000) shouldBe 1_000 + 8 * 60 * 60 * 1000L
        VencimientoToken.calcular("opaco", null, ahoraMillis = 0) shouldBe 8 * 60 * 60 * 1000L
    }
})
