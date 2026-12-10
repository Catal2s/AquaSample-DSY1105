package com.example.aquasample.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado del login.
 * @property usuario lo que escribió: nombre de usuario o correo.
 * @property cargando true mientras espera la respuesta del servidor (deshabilitar el botón).
 * @property restaurando true al abrir la app, mientras se lee la sesión guardada.
 * @property error mensaje para mostrar bajo el formulario (del backend o de validación).
 * @property usuarioActual quien inició sesión; null si no hay sesión.
 */
data class LoginUiState(
    val usuario: String = "",
    val clave: String = "",
    val cargando: Boolean = false,
    val restaurando: Boolean = false,
    val error: String? = null,
    val usuarioActual: Usuario? = null
) {
    val sesionIniciada: Boolean get() = usuarioActual != null
}

/**
 * Login contra el microservicio de usuarios (POST /api/auth/login).
 *
 * Al abrir la app restaura la sesión guardada: funciona sin internet si el token no venció.
 * Después pide GET /api/usuarios/me para traer el rol actualizado; si responde 401 o la
 * cuenta está bloqueada, la sesión se cierra y la app vuelve al login.
 *
 * Al entrar (y al restaurar, si hay conexión) descarga los nombres de los operadores
 * (GET /api/usuarios/nombres) para mostrarlos en las muestras.
 *
 * [usuarioActual][LoginUiState.usuarioActual] sigue a la sesión guardada: si cualquier
 * pantalla recibe un 401, la sesión se borra y aquí queda null.
 */
class LoginViewModel(
    private val repositorio: UsuariosRepository = UsuariosRepository.instancia,
    private val sesion: SesionRepository = SesionRepository.instancia
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState(restaurando = true))
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        // Siempre se copia el valor actual de la sesión: si cambió dos veces seguidas,
        // el StateFlow solo avisa una vez, pero el último valor es el correcto.
        viewModelScope.launch { sesion.sesion.collect { sincronizarUsuario() } }
        viewModelScope.launch { restaurarSesion() }
    }

    fun onUsuarioChange(valor: String) {
        _uiState.update { it.copy(usuario = valor, error = null) }
    }

    fun onClaveChange(valor: String) {
        _uiState.update { it.copy(clave = valor, error = null) }
    }

    /**
     * Valida y llama al backend. El resultado llega por [uiState]: si sale bien,
     * `usuarioActual` deja de ser null y la pantalla navega a `Rutas.inicioDe(rol)`.
     */
    fun iniciarSesion() {
        val estado = _uiState.value
        if (estado.cargando) return
        val error = ValidadorCuenta.obligatorio(estado.usuario, MENSAJE_VACIOS)
            ?: ValidadorCuenta.obligatorio(estado.clave, MENSAJE_VACIOS)
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val resultado = repositorio.login(estado.usuario, estado.clave)) {
                is ResultadoUsuarios.Exito -> {
                    // La clave no queda en memoria después de entrar.
                    _uiState.update { it.copy(cargando = false, clave = "") }
                    sincronizarUsuario()
                    // Nombres de los operadores para las muestras. Si falla, quedan los guardados.
                    repositorio.actualizarNombres()
                }
                is ResultadoUsuarios.Fallo -> _uiState.update {
                    it.copy(cargando = false, error = resultado.mensaje)
                }
            }
        }
    }

    /** Borra el token guardado y deja el formulario vacío. */
    fun cerrarSesion() {
        _uiState.value = LoginUiState()
        viewModelScope.launch { sesion.cerrar() }
    }

    private suspend fun restaurarSesion() {
        val guardada = sesion.restaurar()
        sincronizarUsuario()
        _uiState.update { it.copy(restaurando = false) }
        // Sin conexión se sigue con la sesión guardada; un 401 la cierra dentro del repositorio.
        if (guardada != null) {
            // Primero los nombres guardados, para verlos aunque no haya conexión.
            repositorio.nombresGuardados()
            val perfil = repositorio.miPerfil()
            sincronizarUsuario()
            // Con conexión se actualiza la lista (puede haber operadores nuevos).
            if (perfil is ResultadoUsuarios.Exito) repositorio.actualizarNombres()
        }
    }

    private fun sincronizarUsuario() {
        _uiState.update { it.copy(usuarioActual = sesion.sesion.value?.usuario) }
    }

    companion object {
        const val MENSAJE_VACIOS = "Ingresa usuario y contraseña"
    }
}
