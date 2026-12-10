package com.example.aquasample.viewmodel

import com.example.aquasample.data.Recuperacion
import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RecuperarClaveViewModelSpec : StringSpec({

    lateinit var repositorio: UsuariosRepository

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repositorio = mockk()
    }

    afterTest { Dispatchers.resetMain() }

    val correo = "operador1@aquasample.test"
    val mensaje = "Si el correo esta registrado, se genero un codigo de recuperacion valido por 15 minutos"

    fun paraRestablecer() = RecuperarClaveViewModel(repositorio).apply {
        onCorreoChange(correo)
        onCodigoChange("461803")
        onNuevaClaveChange("NuevaClave2026")
        onConfirmacionChange("NuevaClave2026")
    }

    // ---------- Recuperar ----------

    "un correo inválido no se envía" {
        val vm = RecuperarClaveViewModel(repositorio)
        vm.onCorreoChange("operador1")
        vm.solicitarCodigo()
        vm.uiState.value.errores shouldBe mapOf(CampoCuenta.CORREO to "El correo no tiene un formato válido")
        coVerify(exactly = 0) { repositorio.recuperar(any()) }
    }

    "en modo demostración muestra el código y pasa a Restablecer" {
        coEvery { repositorio.recuperar(correo) } returns ResultadoUsuarios.Exito(Recuperacion(mensaje, 15, "461803"))
        val vm = RecuperarClaveViewModel(repositorio)
        vm.onCorreoChange(correo)
        vm.solicitarCodigo()

        val e = vm.uiState.value
        e.mensaje shouldBe mensaje
        e.codigoDemo shouldBe "461803"
        e.codigoSolicitado.shouldBeTrue()
        e.cargando.shouldBeFalse()

        vm.navegacionHecha()
        vm.uiState.value.codigoSolicitado.shouldBeFalse()
        // El correo queda escrito para la pantalla Restablecer
        vm.uiState.value.correo shouldBe correo
    }

    "si el correo no existe responde lo mismo, sin código" {
        coEvery { repositorio.recuperar(any()) } returns ResultadoUsuarios.Exito(Recuperacion(mensaje, 15, null))
        val vm = RecuperarClaveViewModel(repositorio)
        vm.onCorreoChange("nadie@aquasample.test")
        vm.solicitarCodigo()
        vm.uiState.value.codigoDemo.shouldBeNull()
        vm.uiState.value.mensaje shouldBe mensaje
    }

    "sin conexión al pedir el código" {
        coEvery { repositorio.recuperar(any()) } returns ResultadoUsuarios.Fallo(null, listOf(UsuariosRepository.SIN_CONEXION))
        val vm = RecuperarClaveViewModel(repositorio)
        vm.onCorreoChange(correo)
        vm.solicitarCodigo()
        vm.uiState.value.error shouldBe "No se pudo conectar con el servidor de usuarios"
        vm.uiState.value.codigoSolicitado.shouldBeFalse()
    }

    // ---------- Restablecer ----------

    "valida código de 6 dígitos, la clave nueva y la confirmación" {
        val vm = paraRestablecer()
        vm.onCodigoChange("12a")
        vm.onNuevaClaveChange("corta1")
        vm.onConfirmacionChange("otra")
        vm.restablecer()
        vm.uiState.value.errores shouldBe mapOf(
            CampoCuenta.CODIGO to "El código debe tener 6 dígitos",
            CampoCuenta.CLAVE to "La clave debe tener entre 8 y 64 caracteres",
            CampoCuenta.CONFIRMACION to "Las claves no coinciden"
        )
        coVerify(exactly = 0) { repositorio.restablecer(any(), any(), any()) }
    }

    "restablecer correcto: avisa y vuelve al login sin dejar claves en memoria" {
        coEvery { repositorio.restablecer(correo, "461803", "NuevaClave2026") } returns
            ResultadoUsuarios.Exito("La clave se restablecio correctamente. Ya puedes iniciar sesion")
        val vm = paraRestablecer()
        vm.restablecer()

        val e = vm.uiState.value
        e.claveRestablecida.shouldBeTrue()
        e.mensaje shouldBe "La clave se restablecio correctamente. Ya puedes iniciar sesion"
        e.nuevaClave shouldBe ""
        e.confirmacion shouldBe ""
        e.codigo shouldBe ""
    }

    "código incorrecto o vencido (400): mensaje general del servidor" {
        coEvery { repositorio.restablecer(any(), any(), any()) } returns
            ResultadoUsuarios.Fallo(400, listOf("El codigo vencio. Solicita uno nuevo"))
        val vm = paraRestablecer()
        vm.restablecer()
        vm.uiState.value.error shouldBe "El codigo vencio. Solicita uno nuevo"
        vm.uiState.value.claveRestablecida.shouldBeFalse()
    }

    "error de validación del servidor en la nueva clave queda bajo el campo" {
        coEvery { repositorio.restablecer(any(), any(), any()) } returns
            ResultadoUsuarios.Fallo(400, listOf("nuevaClave: La clave debe tener al menos un numero"))
        val vm = paraRestablecer()
        vm.restablecer()
        vm.uiState.value.errores shouldBe mapOf(CampoCuenta.CLAVE to "La clave debe tener al menos un numero")

        vm.onNuevaClaveChange("OtraClave2026")
        vm.uiState.value.errores shouldBe emptyMap()
    }
})
