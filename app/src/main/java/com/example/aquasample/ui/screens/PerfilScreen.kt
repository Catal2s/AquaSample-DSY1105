package com.example.aquasample.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aquasample.model.Accion
import com.example.aquasample.ui.components.CampoTexto
import com.example.aquasample.ui.components.EstadoCarga
import com.example.aquasample.ui.components.FilaDato
import com.example.aquasample.viewmodel.CampoCuenta
import com.example.aquasample.viewmodel.PerfilViewModel

/**
 * Pantalla de perfil del usuario conectado: muestra su cuenta y permisos, permite editar
 * nombre/correo, cambiar la contraseña y cerrar sesión.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerfilScreen(
    onCerrarSesion: () -> Unit,
    perfilViewModel: PerfilViewModel = viewModel()
) {
    val estado by perfilViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(estado.mensaje) {
        val mensaje = estado.mensaje ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(mensaje)
        perfilViewModel.mensajeMostrado()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (estado.cargando && estado.cuenta == null) {
                EstadoCarga("Cargando perfil...")
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Información de la cuenta",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val cuenta = estado.cuenta
                        if (cuenta != null) {
                            FilaDato("Código", cuenta.codigo)
                            FilaDato("Usuario", "@${cuenta.nombreUsuario}")
                            FilaDato("Rol", cuenta.rol.etiqueta)
                            Text(
                                text = cuenta.rol.perfil.descripcion,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Permisos",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                cuenta.permisos.forEach { accion ->
                                    AssistChip(
                                        onClick = {},
                                        label = { Text(etiquetaAccion(accion), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Sin conexión: mostrando datos guardados de la sesión.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { perfilViewModel.cargar() }) {
                                    Text("Reintentar")
                                }
                            }
                        }
                    }
                }
            }

            estado.error?.let { mensajeError ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = mensajeError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Datos personales",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    CampoTexto(
                        valor = estado.nombreCompleto,
                        onCambio = perfilViewModel::onNombreCompletoChange,
                        etiqueta = "Nombre completo",
                        error = estado.errores[CampoCuenta.NOMBRE_COMPLETO]
                    )
                    CampoTexto(
                        valor = estado.correo,
                        onCambio = perfilViewModel::onCorreoChange,
                        etiqueta = "Correo electrónico",
                        error = estado.errores[CampoCuenta.CORREO],
                        teclado = KeyboardType.Email
                    )
                    Button(
                        onClick = { perfilViewModel.guardarPerfil() },
                        enabled = !estado.guardando,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (estado.guardando) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("GUARDAR CAMBIOS", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Cambiar contraseña",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = estado.claveActual,
                        onValueChange = perfilViewModel::onClaveActualChange,
                        label = { Text("Contraseña actual") },
                        isError = estado.errores[CampoCuenta.CLAVE_ACTUAL] != null,
                        supportingText = estado.errores[CampoCuenta.CLAVE_ACTUAL]?.let { { Text(it) } },
                        enabled = !estado.cambiandoClave,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = estado.nuevaClave,
                        onValueChange = perfilViewModel::onNuevaClaveChange,
                        label = { Text("Nueva contraseña") },
                        isError = estado.errores[CampoCuenta.CLAVE] != null,
                        supportingText = estado.errores[CampoCuenta.CLAVE]?.let { { Text(it) } },
                        enabled = !estado.cambiandoClave,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = estado.confirmacion,
                        onValueChange = perfilViewModel::onConfirmacionChange,
                        label = { Text("Confirmar nueva contraseña") },
                        isError = estado.errores[CampoCuenta.CONFIRMACION] != null,
                        supportingText = estado.errores[CampoCuenta.CONFIRMACION]?.let { { Text(it) } },
                        enabled = !estado.cambiandoClave,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { perfilViewModel.cambiarClave() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { perfilViewModel.cambiarClave() },
                        enabled = !estado.cambiandoClave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (estado.cambiandoClave) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("CAMBIAR CONTRASEÑA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onCerrarSesion,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("CERRAR SESIÓN", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun etiquetaAccion(accion: Accion): String = when (accion) {
    Accion.REGISTRAR_MUESTRA -> "Registrar muestras"
    Accion.REVISAR_MUESTRA -> "Revisar muestras"
    Accion.ELIMINAR_MUESTRA -> "Eliminar muestras"
    Accion.CONSULTAR_HISTORIAL -> "Consultar historial"
    Accion.EXPORTAR -> "Exportar reportes"
    Accion.GESTIONAR_USUARIOS -> "Gestionar usuarios"
    Accion.EDITAR_PERFIL -> "Editar perfil"
}
