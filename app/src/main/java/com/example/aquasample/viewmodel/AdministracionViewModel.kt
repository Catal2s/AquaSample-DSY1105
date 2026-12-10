package com.example.aquasample.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.Accion
import com.example.aquasample.model.CuentaUsuario
import com.example.aquasample.model.Rol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado de la pantalla de administración.
 * @property usuarios lista que cumple los filtros, ordenada por id.
 * @property filtroRol null = todos los roles; @property filtroActivo null = todos, false = bloqueados.
 * @property procesandoId id de la cuenta que se está cambiando (mostrar un indicador en esa fila).
 * @property error mensaje del servidor (403, 404, 409...) o sin conexión.
 * @property mensaje confirmación para un Snackbar; llamar a [AdministracionViewModel.mensajeMostrado].
 */
data class AdministracionUiState(
    val usuarios: List<CuentaUsuario> = emptyList(),
    val filtroRol: Rol? = null,
    val filtroActivo: Boolean? = null,
    val cargando: Boolean = false,
    val procesandoId: Long? = null,
    val error: String? = null,
    val mensaje: String? = null
)

/**
 * Gestión de cuentas (solo con el permiso GESTIONAR_USUARIOS): listar con filtros,
 * cambiar el rol, bloquear o desbloquear y eliminar. Rutas /api/usuarios del contrato.
 */
class AdministracionViewModel(
    private val repositorio: UsuariosRepository = UsuariosRepository.instancia,
    private val sesion: SesionRepository = SesionRepository.instancia
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdministracionUiState())
    val uiState: StateFlow<AdministracionUiState> = _uiState.asStateFlow()

    /** Opciones del selector de rol. */
    val rolesDisponibles: List<Rol> = Rol.entries

    init {
        cargar()
    }

    /**
     * La fila del propio administrador no se puede modificar (el backend responde 409):
     * la pantalla oculta o deshabilita cambiar rol, bloquear y eliminar si esto es false.
     */
    fun puedeModificar(cuenta: CuentaUsuario): Boolean = cuenta.codigo != sesion.sesion.value?.usuario?.id

    fun cargar() {
        if (!tienePermiso()) return
        val e = _uiState.value
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = repositorio.listar(e.filtroRol, e.filtroActivo)) {
                is ResultadoUsuarios.Exito -> _uiState.update { it.copy(cargando = false, usuarios = r.valor) }
                is ResultadoUsuarios.Fallo -> _uiState.update { it.copy(cargando = false, error = r.mensaje) }
            }
        }
    }

    fun cambiarFiltroRol(rol: Rol?) {
        _uiState.update { it.copy(filtroRol = rol) }
        cargar()
    }

    fun cambiarFiltroActivo(activo: Boolean?) {
        _uiState.update { it.copy(filtroActivo = activo) }
        cargar()
    }

    fun cambiarRol(cuenta: CuentaUsuario, rol: Rol) {
        if (rol == cuenta.rol) return
        procesar(cuenta, "Ahora ${cuenta.nombreUsuario} es ${rol.etiqueta}") { repositorio.cambiarRol(cuenta.id, rol) }
    }

    /** activo = false bloquea la cuenta; true la desbloquea. */
    fun cambiarActivo(cuenta: CuentaUsuario, activo: Boolean) {
        val texto = if (activo) "Se desbloqueó a ${cuenta.nombreUsuario}" else "Se bloqueó a ${cuenta.nombreUsuario}"
        procesar(cuenta, texto) { repositorio.cambiarActivo(cuenta.id, activo) }
    }

    /** La pantalla debe pedir confirmación antes, nombrando al usuario. */
    fun eliminar(cuenta: CuentaUsuario) {
        if (!iniciarProceso(cuenta)) return
        viewModelScope.launch {
            when (val r = repositorio.eliminar(cuenta.id)) {
                is ResultadoUsuarios.Exito -> _uiState.update { estado ->
                    estado.copy(
                        procesandoId = null,
                        usuarios = estado.usuarios.filterNot { it.id == cuenta.id },
                        mensaje = "Se eliminó la cuenta de ${cuenta.nombreUsuario}"
                    )
                }
                is ResultadoUsuarios.Fallo -> _uiState.update { it.copy(procesandoId = null, error = r.mensaje) }
            }
        }
    }

    fun mensajeMostrado() {
        _uiState.update { it.copy(mensaje = null) }
    }

    fun errorMostrado() {
        _uiState.update { it.copy(error = null) }
    }

    /** Cambia una cuenta y la reemplaza en la lista (o la quita si ya no cumple los filtros). */
    private fun procesar(cuenta: CuentaUsuario, mensajeExito: String, llamada: suspend () -> ResultadoUsuarios<CuentaUsuario>) {
        if (!iniciarProceso(cuenta)) return
        viewModelScope.launch {
            when (val r = llamada()) {
                is ResultadoUsuarios.Exito -> _uiState.update { estado ->
                    val nueva = r.valor
                    val lista = estado.usuarios
                        .map { if (it.id == nueva.id) nueva else it }
                        .filter { cumpleFiltros(it, estado) }
                    estado.copy(procesandoId = null, usuarios = lista, mensaje = mensajeExito)
                }
                is ResultadoUsuarios.Fallo -> _uiState.update { it.copy(procesandoId = null, error = r.mensaje) }
            }
        }
    }

    /** Una cuenta a la vez, nunca la propia y solo con permiso. */
    private fun iniciarProceso(cuenta: CuentaUsuario): Boolean {
        if (!tienePermiso() || _uiState.value.procesandoId != null) return false
        if (!puedeModificar(cuenta)) {
            _uiState.update { it.copy(error = "No puedes modificar tu propia cuenta desde aquí") }
            return false
        }
        _uiState.update { it.copy(procesandoId = cuenta.id, error = null) }
        return true
    }

    /** Polimorfismo: se pregunta al perfil del rol, no si el rol es ADMINISTRADOR. */
    private fun tienePermiso(): Boolean {
        val permitido = sesion.sesion.value?.usuario?.rol?.perfil?.puede(Accion.GESTIONAR_USUARIOS) == true
        if (!permitido) _uiState.update { it.copy(error = SIN_PERMISO) }
        return permitido
    }

    private fun cumpleFiltros(c: CuentaUsuario, e: AdministracionUiState) =
        (e.filtroRol == null || c.rol == e.filtroRol) && (e.filtroActivo == null || c.activo == e.filtroActivo)

    companion object {
        const val SIN_PERMISO = "Tu rol no tiene permiso para gestionar usuarios"
    }
}
