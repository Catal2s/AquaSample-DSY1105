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
import androidx.navigation.NavController
import com.example.aquasample.ui.components.CampoTexto
import com.example.aquasample.ui.navigation.Rutas
import com.example.aquasample.viewmodel.CampoCuenta
import com.example.aquasample.viewmodel.RecuperarClaveViewModel

/**
 * Paso 2 de recuperación de contraseña: el usuario ingresa el código recibido y su nueva clave.
 */
@Composable
fun RestablecerClaveScreen(
    viewModel: RecuperarClaveViewModel,
    navController: NavController
) {
    val estado by viewModel.uiState.collectAsState()

    LaunchedEffect(estado.claveRestablecida) {
        if (estado.claveRestablecida) {
            viewModel.navegacionHecha()
            navController.popBackStack(Rutas.LOGIN, inclusive = false)
        }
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
            text = "Restablecer contraseña",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        estado.mensaje?.let { mensaje ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = mensaje,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    estado.codigoDemo?.let { codigo ->
                        Text(
                            text = "Código de demostración: $codigo",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        CampoTexto(
            valor = estado.correo,
            onCambio = viewModel::onCorreoChange,
            etiqueta = "Correo electrónico",
            error = estado.errores[CampoCuenta.CORREO],
            teclado = KeyboardType.Email
        )

        CampoTexto(
            valor = estado.codigo,
            onCambio = viewModel::onCodigoChange,
            etiqueta = "Código de 6 dígitos",
            error = estado.errores[CampoCuenta.CODIGO],
            ejemplo = "123456",
            teclado = KeyboardType.Number
        )

        OutlinedTextField(
            value = estado.nuevaClave,
            onValueChange = viewModel::onNuevaClaveChange,
            label = { Text("Nueva contraseña") },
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
            onValueChange = viewModel::onConfirmacionChange,
            label = { Text("Confirmar nueva contraseña") },
            isError = estado.errores[CampoCuenta.CONFIRMACION] != null,
            supportingText = estado.errores[CampoCuenta.CONFIRMACION]?.let { { Text(it) } },
            enabled = !estado.cargando,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { viewModel.restablecer() }),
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
            onClick = { viewModel.restablecer() },
            enabled = !estado.cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Text("RESTABLECER CONTRASEÑA", fontWeight = FontWeight.Bold)
            }
        }
    }
}
