package com.example.aquasample.viewmodel

import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.DatosSesionPrueba.cuenta
import com.example.aquasample.data.sesion.DatosSesionPrueba.sesion
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.Rol
import com.example.aquasample.model.Sesion
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AdministracionViewModelSpec : StringSpec({

    lateinit var repositorio: UsuariosRepository
    lateinit var sesionRepo: SesionRepository
    lateinit var flujo: MutableStateFlow<Sesion?>

    val admin = cuenta(5, nombreUsuario = "admin1", rol = Rol.ADMINISTRADOR)
    val op1 = cuenta(1)
    val op2 = cuenta(2)
    val todos = listOf(op1, op2, admin)

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repositorio = mockk()
        sesionRepo = mockk()
        flujo = MutableStateFlow(sesion(Rol.ADMINISTRADOR, "U5"))
        every { sesionRepo.sesion } returns flujo
        coEvery { repositorio.listar(null, null) } returns ResultadoUsuarios.Exito(todos)
    }

    afterTest { Dispatchers.resetMain() }

    fun nuevo() = AdministracionViewModel(repositorio, sesionRepo)

    "al abrir lista todos los usuarios" {
        val vm = nuevo()
        vm.uiState.value.usuarios shouldBe todos
        vm.uiState.value.cargando.shouldBeFalse()
        vm.rolesDisponibles shouldBe Rol.entries
    }

    "sin el permiso GESTIONAR_USUARIOS no llama al servidor" {
        flujo.value = sesion(Rol.SUPERVISOR, "U3")
        val vm = nuevo()
        vm.uiState.value.error shouldBe AdministracionViewModel.SIN_PERMISO
        vm.cambiarActivo(op1, false)
        coVerify(exactly = 0) { repositorio.listar(any(), any()) }
        coVerify(exactly = 0) { repositorio.cambiarActivo(any(), any()) }
    }

    "los filtros de rol y activo se envían al servidor" {
        coEvery { repositorio.listar(Rol.OPERADOR, null) } returns ResultadoUsuarios.Exito(listOf(op1, op2))
        coEvery { repositorio.listar(Rol.OPERADOR, false) } returns ResultadoUsuarios.Exito(emptyList())
        val vm = nuevo()

        vm.cambiarFiltroRol(Rol.OPERADOR)
        vm.uiState.value.usuarios shouldBe listOf(op1, op2)
        vm.cambiarFiltroActivo(false)
        vm.uiState.value.usuarios shouldBe emptyList()
        vm.uiState.value.filtroRol shouldBe Rol.OPERADOR
        vm.uiState.value.filtroActivo shouldBe false
    }

    "la fila propia no se puede modificar" {
        val vm = nuevo()
        vm.puedeModificar(admin).shouldBeFalse()
        vm.puedeModificar(op1).shouldBeTrue()

        vm.eliminar(admin)
        vm.uiState.value.error shouldBe "No puedes modificar tu propia cuenta desde aquí"
        coVerify(exactly = 0) { repositorio.eliminar(any()) }
    }

    "cambiar el rol reemplaza la fila y avisa" {
        val ascendido = op1.copy(rol = Rol.SUPERVISOR)
        coEvery { repositorio.cambiarRol(1, Rol.SUPERVISOR) } returns ResultadoUsuarios.Exito(ascendido)
        val vm = nuevo()
        vm.cambiarRol(op1, Rol.SUPERVISOR)

        vm.uiState.value.usuarios shouldBe listOf(ascendido, op2, admin)
        vm.uiState.value.mensaje shouldBe "Ahora operador1 es Supervisor técnico"
        vm.uiState.value.procesandoId.shouldBeNull()
        vm.mensajeMostrado()
        vm.uiState.value.mensaje.shouldBeNull()
    }

    "elegir el mismo rol no llama al servidor" {
        val vm = nuevo()
        vm.cambiarRol(op1, Rol.OPERADOR)
        coVerify(exactly = 0) { repositorio.cambiarRol(any(), any()) }
    }

    "si la cuenta ya no cumple el filtro, sale de la lista" {
        coEvery { repositorio.listar(null, true) } returns ResultadoUsuarios.Exito(todos)
        coEvery { repositorio.cambiarActivo(2, false) } returns ResultadoUsuarios.Exito(op2.copy(activo = false))
        val vm = nuevo()
        vm.cambiarFiltroActivo(true)

        vm.cambiarActivo(op2, false)

        vm.uiState.value.usuarios shouldBe listOf(op1, admin)
        vm.uiState.value.mensaje shouldBe "Se bloqueó a operador2"
    }

    "desbloquear" {
        coEvery { repositorio.cambiarActivo(2, true) } returns ResultadoUsuarios.Exito(op2)
        val vm = nuevo()
        vm.cambiarActivo(op2.copy(activo = false), true)
        vm.uiState.value.mensaje shouldBe "Se desbloqueó a operador2"
    }

    "eliminar quita la fila" {
        coEvery { repositorio.eliminar(2) } returns ResultadoUsuarios.Exito(Unit)
        val vm = nuevo()
        vm.eliminar(op2)
        vm.uiState.value.usuarios shouldBe listOf(op1, admin)
        vm.uiState.value.mensaje shouldBe "Se eliminó la cuenta de operador2"
    }

    "una cuenta a la vez: mientras procesa ignora otras acciones" {
        val respuesta = CompletableDeferred<ResultadoUsuarios<Unit>>()
        coEvery { repositorio.eliminar(1) } coAnswers { respuesta.await() }
        val vm = nuevo()
        vm.eliminar(op1)
        vm.uiState.value.procesandoId shouldBe 1
        vm.eliminar(op2)
        respuesta.complete(ResultadoUsuarios.Exito(Unit))
        coVerify(exactly = 0) { repositorio.eliminar(2) }
    }

    "último administrador (409): muestra el mensaje del servidor" {
        val otroAdmin = cuenta(6, rol = Rol.ADMINISTRADOR)
        coEvery { repositorio.cambiarRol(6, Rol.OPERADOR) } returns
            ResultadoUsuarios.Fallo(409, listOf("Debe quedar al menos un administrador activo"))
        val vm = nuevo()
        vm.cambiarRol(otroAdmin, Rol.OPERADOR)
        vm.uiState.value.error shouldBe "Debe quedar al menos un administrador activo"
        vm.uiState.value.procesandoId.shouldBeNull()
        vm.errorMostrado()
        vm.uiState.value.error.shouldBeNull()
    }

    "sin permiso en el servidor (403) o cuenta inexistente (404)" {
        coEvery { repositorio.listar(null, null) } returns
            ResultadoUsuarios.Fallo(403, listOf("Tu rol (Operador de muestreo) no tiene permiso para gestionar usuarios"))
        coEvery { repositorio.eliminar(9) } returns ResultadoUsuarios.Fallo(404, listOf("No existe el usuario con id 9"))
        val vm = nuevo()
        vm.uiState.value.error shouldBe "Tu rol (Operador de muestreo) no tiene permiso para gestionar usuarios"

        vm.eliminar(cuenta(9))
        vm.uiState.value.error shouldBe "No existe el usuario con id 9"
    }

    "sin conexión: avisa y deja la lista vacía" {
        coEvery { repositorio.listar(null, null) } returns ResultadoUsuarios.Fallo(null, listOf(UsuariosRepository.SIN_CONEXION))
        val vm = nuevo()
        vm.uiState.value.error shouldBe "No se pudo conectar con el servidor de usuarios"
        vm.uiState.value.usuarios shouldBe emptyList()
    }

    "sesión vencida (401) al listar" {
        coEvery { repositorio.listar(null, null) } returns
            ResultadoUsuarios.Fallo(401, listOf("El token no es valido o ya vencio. Inicia sesion de nuevo"), sesionCerrada = true)
        nuevo().uiState.value.error shouldBe "El token no es valido o ya vencio. Inicia sesion de nuevo"
    }
})
