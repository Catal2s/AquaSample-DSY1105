package com.example.aquasample.viewmodel

import com.example.aquasample.data.ResultadoUsuarios
import io.kotest.core.spec.style.StringSpec
import io.kotest.data.forAll
import io.kotest.data.row
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

/** Las mismas reglas del backend de usuarios (docs/API_USUARIOS.md, "Validaciones de los campos"). */
class ValidadorCuentaSpec : StringSpec({

    "nombre de usuario: obligatorio, 3 a 30 caracteres, sin espacios ni @" {
        forAll(
            row("", "El nombre de usuario es obligatorio"),
            row("   ", "El nombre de usuario es obligatorio"),
            row("ab", "El nombre de usuario debe tener entre 3 y 30 caracteres"),
            row("a".repeat(31), "El nombre de usuario debe tener entre 3 y 30 caracteres"),
            row("operador 3", "El nombre de usuario solo puede tener letras, números, punto, guion y guion bajo, sin espacios"),
            row("op@demo", "El nombre de usuario solo puede tener letras, números, punto, guion y guion bajo, sin espacios")
        ) { valor, mensaje -> ValidadorCuenta.nombreUsuario(valor) shouldBe mensaje }

        ValidadorCuenta.nombreUsuario("operador.3_a-b").shouldBeNull()
        ValidadorCuenta.nombreUsuario(" abc ").shouldBeNull()
        ValidadorCuenta.nombreUsuario("a".repeat(30)).shouldBeNull()
    }

    "nombre completo: obligatorio y de 3 a 80 caracteres" {
        ValidadorCuenta.nombreCompleto("").shouldBe("El nombre completo es obligatorio")
        ValidadorCuenta.nombreCompleto("Al").shouldBe("El nombre completo debe tener entre 3 y 80 caracteres")
        ValidadorCuenta.nombreCompleto("a".repeat(81)).shouldBe("El nombre completo debe tener entre 3 y 80 caracteres")
        ValidadorCuenta.nombreCompleto("Ana").shouldBeNull()
    }

    "correo: obligatorio, formato algo@dominio.ext y máximo 120" {
        forAll(
            row("", "El correo es obligatorio"),
            row("operador1", "El correo no tiene un formato válido"),
            row("operador1@aquasample", "El correo no tiene un formato válido"),
            row("a".repeat(111) + "@demo.test", "El correo no puede superar 120 caracteres")
        ) { valor, mensaje -> ValidadorCuenta.correo(valor) shouldBe mensaje }
        ValidadorCuenta.correo(" operador1@aquasample.test ").shouldBeNull()
    }

    "clave nueva: 8 a 64 caracteres, con al menos una letra y un número" {
        forAll(
            row("", "La clave es obligatoria"),
            row("abc1", "La clave debe tener entre 8 y 64 caracteres"),
            row("a1".repeat(33), "La clave debe tener entre 8 y 64 caracteres"),
            row("12345678", "La clave debe tener al menos una letra"),
            row("abcdefgh", "La clave debe tener al menos un número"),
            // Igual que el backend, solo cuentan los dígitos 0 a 9
            row("abcdefg٣", "La clave debe tener al menos un número")
        ) { valor, mensaje -> ValidadorCuenta.claveNueva(valor) shouldBe mensaje }
        ValidadorCuenta.claveNueva("Clave2026").shouldBeNull()
        ValidadorCuenta.claveNueva("ñandú2026").shouldBeNull()
    }

    "confirmación de la clave" {
        ValidadorCuenta.confirmacion("Clave2026", "").shouldBe("Repite la clave")
        ValidadorCuenta.confirmacion("Clave2026", "Clave2027").shouldBe("Las claves no coinciden")
        ValidadorCuenta.confirmacion("Clave2026", "Clave2026").shouldBeNull()
    }

    "código de recuperación: 6 dígitos" {
        ValidadorCuenta.codigo("12345").shouldBe("El código debe tener 6 dígitos")
        ValidadorCuenta.codigo("12345a").shouldBe("El código debe tener 6 dígitos")
        ValidadorCuenta.codigo("1234567").shouldBe("El código debe tener 6 dígitos")
        ValidadorCuenta.codigo(" 461803 ").shouldBeNull()
    }

    "campo obligatorio" {
        ValidadorCuenta.obligatorio(" ", "Falta").shouldBe("Falta")
        ValidadorCuenta.obligatorio("x", "Falta").shouldBeNull()
    }

    "los errores del servidor se reparten por campo y el resto queda general" {
        val fallo = ResultadoUsuarios.Fallo(
            400,
            listOf(
                "clave: La clave debe tener al menos un numero",
                "clave: La clave debe tener entre 8 y 64 caracteres",
                "usuario: El usuario o correo es obligatorio",
                "correo: El correo no tiene un formato valido",
                "El cuerpo de la solicitud no es valido: revisa el JSON y los valores permitidos"
            )
        )
        val repartidos = fallo.repartir(setOf(CampoCuenta.CLAVE, CampoCuenta.CORREO))
        repartidos.porCampo shouldBe mapOf(
            CampoCuenta.CLAVE to "La clave debe tener al menos un numero\nLa clave debe tener entre 8 y 64 caracteres",
            CampoCuenta.CORREO to "El correo no tiene un formato valido"
        )
        // El campo "usuario" no está en este formulario: su mensaje no se pierde, va al general.
        repartidos.general shouldBe "usuario: El usuario o correo es obligatorio\n" +
            "El cuerpo de la solicitud no es valido: revisa el JSON y los valores permitidos"
    }

    "si ningún mensaje es de un campo del formulario, todo queda como mensaje general" {
        val fallo = ResultadoUsuarios.Fallo(400, listOf("usuario: El usuario o correo es obligatorio"))
        fallo.repartir(setOf(CampoCuenta.CORREO)) shouldBe
            ErroresFormulario(emptyMap(), "usuario: El usuario o correo es obligatorio")
        CampoCuenta.desde("nuevaClave") shouldBe CampoCuenta.CLAVE
        CampoCuenta.desde("otro").shouldBeNull()
    }

    "con errores de campo y sin mensajes generales no hay mensaje general" {
        val fallo = ResultadoUsuarios.Fallo(400, listOf("correo: El correo no tiene un formato valido"))
        fallo.repartir(setOf(CampoCuenta.CORREO)).general.shouldBeNull()
    }
})
