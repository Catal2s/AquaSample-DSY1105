package com.example.aquasample.data.sesion

import com.example.aquasample.data.sesion.DatosSesionPrueba.AlmacenEnMemoria
import com.example.aquasample.data.sesion.DatosSesionPrueba.almacenEnArchivo
import com.example.aquasample.data.sesion.DatosSesionPrueba.almacenTemporal
import com.example.aquasample.data.sesion.DatosSesionPrueba.sesion
import com.example.aquasample.model.Rol
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

/** La sesión se guarda en DataStore y sobrevive a cerrar la app mientras el token no venza. */
class SesionRepositorySpec : StringSpec({

    "guarda la sesión en un archivo y la restaura al abrir la app de nuevo (sin internet)" {
        val almacen = almacenEnArchivo()
        val original = sesion(Rol.SUPERVISOR, "U3", venceEnMillis = 2_000)
        SesionRepository(almacen, ahora = { 1_000 }).guardar(original)

        // Otra instancia con el mismo archivo, como al volver a abrir la app.
        val reabierta = SesionRepository(almacen, ahora = { 1_500 })
        reabierta.restaurar() shouldBe original
        reabierta.sesion.value shouldBe original
        reabierta.tokenActual shouldBe "token-U3"
    }

    "guarda código, nombre de usuario, nombre completo, correo y rol" {
        val almacen = almacenTemporal()
        SesionRepository(almacen).guardar(sesion(Rol.ADMINISTRADOR, "U5"))

        val u = SesionRepository(almacen).restaurar()!!.usuario
        u.id shouldBe "U5"
        u.usuario shouldBe "operador5"
        u.nombre shouldBe "Usuario Demo 5"
        u.correo shouldBe "operador5@aquasample.test"
        u.rol shouldBe Rol.ADMINISTRADOR
    }

    "una sesión vencida no se restaura y se borra" {
        val almacen = almacenTemporal()
        SesionRepository(almacen, ahora = { 1_000 }).guardar(sesion(venceEnMillis = 2_000))

        val despues = SesionRepository(almacen, ahora = { 2_000 })
        despues.restaurar().shouldBeNull()
        despues.sesion.value.shouldBeNull()
        // Quedó borrada: aunque el reloj vuelva atrás, ya no está.
        SesionRepository(almacen, ahora = { 0 }).restaurar().shouldBeNull()
    }

    "sin sesión guardada restaurar devuelve null" {
        SesionRepository(almacenTemporal()).restaurar().shouldBeNull()
    }

    "si el archivo no se puede leer, parte sin sesión (no se cae)" {
        SesionRepository(AlmacenEnMemoria(falla = true)).restaurar().shouldBeNull()
    }

    "el token deja de enviarse cuando vence, aunque la app siga abierta" {
        var reloj = 1_000L
        val repo = SesionRepository(almacenTemporal(), ahora = { reloj })
        repo.guardar(sesion(venceEnMillis = 2_000))
        repo.tokenActual shouldBe "token-U1"

        reloj = 2_000
        repo.tokenActual.shouldBeNull()
    }

    "cerrar borra la sesión guardada y avisa con null" {
        val almacen = almacenTemporal()
        val repo = SesionRepository(almacen)
        repo.guardar(sesion())

        repo.cerrar()

        repo.sesion.value.shouldBeNull()
        repo.tokenActual.shouldBeNull()
        SesionRepository(almacen).restaurar().shouldBeNull()
    }

    "actualizar el usuario mantiene el token" {
        val almacen = almacenTemporal()
        val repo = SesionRepository(almacen)
        val s = sesion(Rol.OPERADOR, "U1")
        repo.guardar(s)

        val nuevo = s.usuario.copy(nombre = "Operador Demo Uno", rol = Rol.SUPERVISOR)
        repo.actualizarUsuario(nuevo)

        repo.sesion.value shouldBe s.copy(usuario = nuevo)
        SesionRepository(almacen).restaurar()?.usuario shouldBe nuevo
    }

    "actualizar el usuario sin sesión no hace nada" {
        val repo = SesionRepository(almacenTemporal())
        repo.actualizarUsuario(sesion().usuario)
        repo.sesion.value.shouldBeNull()
    }
})
