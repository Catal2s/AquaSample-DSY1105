package com.example.aquasample.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.model.CuentaUsuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado de la pantalla de registro.
 * @property errores mensaje bajo cada campo (validación local o del servidor).
 * @property error mensaje general, por ejemplo "El nombre de usuario ya existe" (409) o sin conexión.
 * @property cargando true mientras se envía (deshabilitar el botón).
 * @property cuentaCreada no es null cuando el registro salió bien: volver al login con el usuario escrito.
 */
data class RegistroUiState(
    val nombreUsuario: String = "",
    val nombreCompleto: String = "",
    val correo: String = "",
    val clave: String = "",
    val confirmacion: String = "",
    val errores: Map<CampoCuenta, String> = emptyMap(),
    val error: String? = null,
    val cargando: Boolean = false,
    val cuentaCreada: CuentaUsuario? = null
)

/**
 * Registro de una cuenta nueva (POST /api/auth/registro). La cuenta queda como OPERADOR
 * y no inicia sesión: después del registro el usuario entra por el login.
 */
class RegistroViewModel(
    private val repositorio: UsuariosRepository = UsuariosRepository.instancia
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegistroUiState())
    val uiState: StateFlow<RegistroUiState> = _uiState.asStateFlow()

    fun onNombreUsuarioChange(valor: String) = cambiar(CampoCuenta.NOMBRE_USUARIO) { it.copy(nombreUsuario = valor) }
    fun onNombreCompletoChange(valor: String) = cambiar(CampoCuenta.NOMBRE_COMPLETO) { it.copy(nombreCompleto = valor) }
    fun onCorreoChange(valor: String) = cambiar(CampoCuenta.CORREO) { it.copy(correo = valor) }
    fun onClaveChange(valor: String) = cambiar(CampoCuenta.CLAVE) { it.copy(clave = valor) }
    fun onConfirmacionChange(valor: String) = cambiar(CampoCuenta.CONFIRMACION) { it.copy(confirmacion = valor) }

    fun registrar() {
        val e = _uiState.value
        if (e.cargando) return
        val errores = erroresDe(
            CampoCuenta.NOMBRE_USUARIO to ValidadorCuenta.nombreUsuario(e.nombreUsuario),
            CampoCuenta.NOMBRE_COMPLETO to ValidadorCuenta.nombreCompleto(e.nombreCompleto),
            CampoCuenta.CORREO to ValidadorCuenta.correo(e.correo),
            CampoCuenta.CLAVE to ValidadorCuenta.claveNueva(e.clave),
            CampoCuenta.CONFIRMACION to ValidadorCuenta.confirmacion(e.clave, e.confirmacion)
        )
        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, error = null) }
            return
        }
        _uiState.update { it.copy(cargando = true, errores = emptyMap(), error = null) }
        viewModelScope.launch {
            when (val r = repositorio.registrar(e.nombreUsuario, e.nombreCompleto, e.correo, e.clave)) {
                is ResultadoUsuarios.Exito -> _uiState.update {
                    it.copy(cargando = false, clave = "", confirmacion = "", cuentaCreada = r.valor)
                }
                is ResultadoUsuarios.Fallo -> {
                    val repartidos = r.repartir(CAMPOS)
                    _uiState.update { it.copy(cargando = false, errores = repartidos.porCampo, error = repartidos.general) }
                }
            }
        }
    }

    /** Llamar después de navegar al login, para no volver a navegar al recomponer. */
    fun registroMostrado() {
        _uiState.value = RegistroUiState()
    }

    /** Al escribir en un campo se borra su error y el mensaje general. */
    private fun cambiar(campo: CampoCuenta, cambio: (RegistroUiState) -> RegistroUiState) {
        _uiState.update { cambio(it).copy(errores = it.errores - campo, error = null) }
    }

    private companion object {
        val CAMPOS = setOf(
            CampoCuenta.NOMBRE_USUARIO, CampoCuenta.NOMBRE_COMPLETO, CampoCuenta.CORREO, CampoCuenta.CLAVE
        )
    }
}
