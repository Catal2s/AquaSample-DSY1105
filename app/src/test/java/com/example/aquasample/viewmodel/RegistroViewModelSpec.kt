package com.example.aquasample.viewmodel

import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.DatosSesionPrueba.cuenta
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.maps.shouldContainKeys
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroViewModelSpec : StringSpec({

    lateinit var repositorio: UsuariosRepository

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repositorio = mockk()
    }

    afterTest { Dispatchers.resetMain() }

    fun completo() = RegistroViewModel(repositorio).apply {
        onNombreUsuarioChange("operador3")
        onNombreCompletoChange("Operador Demo 03")
        onCorreoChange("operador3@aquasample.test")
        onClaveChange("Clave2026")
        onConfirmacionChange("Clave2026")
    }

    fun responde(resultado: ResultadoUsuarios<com.example.aquasample.model.CuentaUsuario>) {
        coEvery { repositorio.registrar(any(), any(), any(), any()) } returns resultado
    }

    "con el formulario vacío marca todos los campos y no llama al servidor" {
        val vm = RegistroViewModel(repositorio)
        vm.registrar()
        vm.uiState.value.errores.shouldContainKeys(
            CampoCuenta.NOMBRE_USUARIO, CampoCuenta.NOMBRE_COMPLETO, CampoCuenta.CORREO,
            CampoCuenta.CLAVE, CampoCuenta.CONFIRMACION
        )
        coVerify(exactly = 0) { repositorio.registrar(any(), any(), any(), any()) }
    }

    "valida la clave y su confirmación con las reglas del backend" {
        val vm = completo()
        vm.onClaveChange("12345678")
        vm.onConfirmacionChange("1234567")
        vm.registrar()
        vm.uiState.value.errores shouldBe mapOf(
            CampoCuenta.CLAVE to "La clave debe tener al menos una letra",
            CampoCuenta.CONFIRMACION to "Las claves no coinciden"
        )
    }

    "al corregir un campo se borra solo su error" {
        val vm = RegistroViewModel(repositorio)
        vm.registrar()
        vm.onCorreoChange("a@b.cl")
        vm.uiState.value.errores.shouldNotContainKey(CampoCuenta.CORREO)
        vm.uiState.value.errores.shouldContainKeys(CampoCuenta.CLAVE)
    }

    "registro correcto: entrega la cuenta creada y borra las claves" {
        responde(ResultadoUsuarios.Exito(cuenta(6, nombreUsuario = "operador3")))
        val vm = completo()
        vm.registrar()

        val e = vm.uiState.value
        e.cuentaCreada?.nombreUsuario shouldBe "operador3"
        e.clave shouldBe ""
        e.confirmacion shouldBe ""
        e.cargando.shouldBeFalse()
        coVerify { repositorio.registrar("operador3", "Operador Demo 03", "operador3@aquasample.test", "Clave2026") }

        vm.registroMostrado()
        vm.uiState.value shouldBe RegistroUiState()
    }

    "mientras envía queda cargando y no envía dos veces" {
        val respuesta = CompletableDeferred<ResultadoUsuarios<com.example.aquasample.model.CuentaUsuario>>()
        coEvery { repositorio.registrar(any(), any(), any(), any()) } coAnswers { respuesta.await() }
        val vm = completo()
        vm.registrar()
        vm.uiState.value.cargando.shouldBeTrue()
        vm.registrar()
        respuesta.complete(ResultadoUsuarios.Exito(cuenta(6)))
        coVerify(exactly = 1) { repositorio.registrar(any(), any(), any(), any()) }
    }

    "error 400 del servidor: cada mensaje queda bajo su campo" {
        responde(ResultadoUsuarios.Fallo(400, listOf("correo: El correo no tiene un formato valido")))
        val vm = completo()
        vm.registrar()
        vm.uiState.value.errores shouldBe mapOf(CampoCuenta.CORREO to "El correo no tiene un formato valido")
        vm.uiState.value.error.shouldBeNull()
    }

    "usuario repetido (409): mensaje general" {
        responde(ResultadoUsuarios.Fallo(409, listOf("El nombre de usuario ya existe")))
        val vm = completo()
        vm.registrar()
        vm.uiState.value.error shouldBe "El nombre de usuario ya existe"
        vm.uiState.value.errores.shouldBeEmpty()
        vm.uiState.value.cuentaCreada.shouldBeNull()
    }

    "sin conexión: avisa y deja los datos escritos" {
        responde(ResultadoUsuarios.Fallo(null, listOf(UsuariosRepository.SIN_CONEXION)))
        val vm = completo()
        vm.registrar()
        vm.uiState.value.error shouldBe "No se pudo conectar con el servidor de usuarios"
        vm.uiState.value.nombreUsuario shouldBe "operador3"

        vm.onNombreUsuarioChange("operador4")
        vm.uiState.value.error.shouldBeNull()
    }
})
