package com.example.aquasample.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aquasample.R
import com.example.aquasample.model.CuentaUsuario
import com.example.aquasample.model.Rol
import com.example.aquasample.ui.components.EstadoCarga
import com.example.aquasample.ui.components.EstadoError
import com.example.aquasample.ui.components.EstadoVacio
import com.example.aquasample.viewmodel.AdministracionViewModel

/**
 * Pantalla de administración de cuentas (solo para roles con permiso GESTIONAR_USUARIOS).
 * Permite filtrar por rol/estado, cambiar el rol, bloquear/desbloquear y eliminar cuentas.
 */
@Composable
fun AdministracionScreen(
    adminViewModel: AdministracionViewModel = viewModel()
) {
    val estado by adminViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var cuentaAEliminar by remember { mutableStateOf<CuentaUsuario?>(null) }

    LaunchedEffect(estado.mensaje) {
        val mensaje = estado.mensaje ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(mensaje)
        adminViewModel.mensajeMostrado()
    }

    cuentaAEliminar?.let { cuenta ->
        AlertDialog(
            onDismissRequest = { cuentaAEliminar = null },
            title = { Text("Eliminar cuenta") },
            text = {
                Text("¿Seguro que deseas eliminar la cuenta de ${cuenta.nombreCompleto} (@${cuenta.nombreUsuario})? Esta acción no se puede deshacer.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        adminViewModel.eliminar(cuenta)
                        cuentaAEliminar = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { cuentaAEliminar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            FiltrosAdministracion(
                rolesDisponibles = adminViewModel.rolesDisponibles,
                filtroRol = estado.filtroRol,
                filtroActivo = estado.filtroActivo,
                onCambiarRol = adminViewModel::cambiarFiltroRol,
                onCambiarActivo = adminViewModel::cambiarFiltroActivo
            )

            if (estado.error != null && estado.usuarios.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = estado.error!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { adminViewModel.errorMostrado() }) {
                            Text("Cerrar")
                        }
                    }
                }
            }

            when {
                estado.cargando && estado.usuarios.isEmpty() -> {
                    EstadoCarga("Cargando usuarios...")
                }
                estado.error != null && estado.usuarios.isEmpty() -> {
                    EstadoError(
                        mensaje = estado.error!!,
                        onReintentar = { adminViewModel.cargar() }
                    )
                }
                estado.usuarios.isEmpty() -> {
                    EstadoVacio(
                        titulo = "Sin usuarios",
                        mensaje = "No hay cuentas que coincidan con los filtros seleccionados.",
                        textoAccion = "Limpiar filtros",
                        onAccion = {
                            adminViewModel.cambiarFiltroRol(null)
                            adminViewModel.cambiarFiltroActivo(null)
                        }
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(estado.usuarios, key = { it.id }) { cuenta ->
                            TarjetaCuentaUsuario(
                                cuenta = cuenta,
                                rolesDisponibles = adminViewModel.rolesDisponibles,
                                puedeModificar = adminViewModel.puedeModificar(cuenta),
                                procesando = estado.procesandoId == cuenta.id,
                                ocupado = estado.procesandoId != null,
                                onCambiarRol = { rol -> adminViewModel.cambiarRol(cuenta, rol) },
                                onCambiarActivo = { activo -> adminViewModel.cambiarActivo(cuenta, activo) },
                                onSolicitarEliminar = { cuentaAEliminar = cuenta }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiltrosAdministracion(
    rolesDisponibles: List<Rol>,
    filtroRol: Rol?,
    filtroActivo: Boolean?,
    onCambiarRol: (Rol?) -> Unit,
    onCambiarActivo: (Boolean?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filtroRol == null,
                onClick = { onCambiarRol(null) },
                label = { Text("Todos los roles") }
            )
            rolesDisponibles.forEach { rol ->
                FilterChip(
                    selected = filtroRol == rol,
                    onClick = { onCambiarRol(if (filtroRol == rol) null else rol) },
                    label = { Text(rol.etiqueta) }
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filtroActivo == null,
                onClick = { onCambiarActivo(null) },
                label = { Text("Todos") }
            )
            FilterChip(
                selected = filtroActivo == true,
                onClick = { onCambiarActivo(if (filtroActivo == true) null else true) },
                label = { Text("Activos") }
            )
            FilterChip(
                selected = filtroActivo == false,
                onClick = { onCambiarActivo(if (filtroActivo == false) null else false) },
                label = { Text("Bloqueados") }
            )
        }
    }
}

@Composable
private fun TarjetaCuentaUsuario(
    cuenta: CuentaUsuario,
    rolesDisponibles: List<Rol>,
    puedeModificar: Boolean,
    procesando: Boolean,
    ocupado: Boolean,
    onCambiarRol: (Rol) -> Unit,
    onCambiarActivo: (Boolean) -> Unit,
    onSolicitarEliminar: () -> Unit
) {
    var menuRolAbierto by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cuenta.nombreCompleto,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@${cuenta.nombreUsuario} · ${cuenta.codigo}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (cuenta.activo) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (cuenta.activo) "Activo" else "Bloqueado",
                        color = if (cuenta.activo) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = cuenta.correo,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Rol: ${cuenta.rol.etiqueta}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )

            if (procesando) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (puedeModificar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { menuRolAbierto = true },
                            enabled = !ocupado
                        ) {
                            Text("Cambiar rol")
                            Icon(
                                painter = painterResource(R.drawable.ic_desplegar),
                                contentDescription = null
                            )
                        }
                        DropdownMenu(
                            expanded = menuRolAbierto,
                            onDismissRequest = { menuRolAbierto = false }
                        ) {
                            rolesDisponibles.forEach { rol ->
                                DropdownMenuItem(
                                    text = { Text(rol.etiqueta) },
                                    onClick = {
                                        menuRolAbierto = false
                                        onCambiarRol(rol)
                                    }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onCambiarActivo(!cuenta.activo) },
                        enabled = !ocupado
                    ) {
                        Text(if (cuenta.activo) "Bloquear" else "Desbloquear")
                    }

                    TextButton(
                        onClick = onSolicitarEliminar,
                        enabled = !ocupado,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Eliminar")
                    }
                }
            } else {
                Text(
                    text = "Tu cuenta actual",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
