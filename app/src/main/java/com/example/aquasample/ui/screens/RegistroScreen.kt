package com.example.aquasample.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.aquasample.ui.components.CampoTexto
import com.example.aquasample.ui.navigation.Rutas
import com.example.aquasample.viewmodel.CampoCuenta
import com.example.aquasample.viewmodel.LoginViewModel
import com.example.aquasample.viewmodel.RegistroViewModel

/**
 * Pantalla de registro de una nueva cuenta de operador.
 */
@Composable
fun RegistroScreen(
    loginViewModel: LoginViewModel,
    navController: NavController,
    registroViewModel: RegistroViewModel = viewModel()
) {
    val estado by registroViewModel.uiState.collectAsState()

    LaunchedEffect(estado.cuentaCreada) {
        val cuenta = estado.cuentaCreada ?: return@LaunchedEffect
        loginViewModel.onUsuarioChange(cuenta.nombreUsuario)
        registroViewModel.registroMostrado()
        navController.popBackStack(Rutas.LOGIN, inclusive = false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Crear cuenta",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Las cuentas nuevas se crean con rol Operador de muestreo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        CampoTexto(
            valor = estado.nombreUsuario,
            onCambio = registroViewModel::onNombreUsuarioChange,
            etiqueta = "Nombre de usuario",
            error = estado.errores[CampoCuenta.NOMBRE_USUARIO],
            ejemplo = "ej: jperez"
        )

        CampoTexto(
            valor = estado.nombreCompleto,
            onCambio = registroViewModel::onNombreCompletoChange,
            etiqueta = "Nombre completo",
            error = estado.errores[CampoCuenta.NOMBRE_COMPLETO],
            ejemplo = "ej: Juan Pérez"
        )

        CampoTexto(
            valor = estado.correo,
            onCambio = registroViewModel::onCorreoChange,
            etiqueta = "Correo electrónico",
            error = estado.errores[CampoCuenta.CORREO],
            ejemplo = "ej: juan@aquasample.cl",
            teclado = KeyboardType.Email
        )

        OutlinedTextField(
            value = estado.clave,
            onValueChange = registroViewModel::onClaveChange,
            label = { Text("Contraseña") },
            isError = estado.errores[CampoCuenta.CLAVE] != null,
            supportingText = estado.errores[CampoCuenta.CLAVE]?.let { { Text(it) } },
            enabled = !estado.cargando,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = estado.confirmacion,
            onValueChange = registroViewModel::onConfirmacionChange,
            label = { Text("Confirmar contraseña") },
            isError = estado.errores[CampoCuenta.CONFIRMACION] != null,
            supportingText = estado.errores[CampoCuenta.CONFIRMACION]?.let { { Text(it) } },
            enabled = !estado.cargando,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { registroViewModel.registrar() }),
            modifier = Modifier.fillMaxWidth()
        )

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

        Button(
            onClick = { registroViewModel.registrar() },
            enabled = !estado.cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Text("CREAR CUENTA", fontWeight = FontWeight.Bold)
            }
        }

        TextButton(
            onClick = { navController.popBackStack() },
            enabled = !estado.cargando
        ) {
            Text("¿Ya tienes cuenta? Inicia sesión")
        }
    }
}
