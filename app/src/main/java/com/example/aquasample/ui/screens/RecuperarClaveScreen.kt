package com.example.aquasample.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.aquasample.ui.components.CampoTexto
import com.example.aquasample.ui.navigation.Rutas
import com.example.aquasample.viewmodel.CampoCuenta
import com.example.aquasample.viewmodel.RecuperarClaveViewModel

/**
 * Paso 1 de recuperación de contraseña: el usuario ingresa su correo para solicitar un código.
 */
@Composable
fun RecuperarClaveScreen(
    viewModel: RecuperarClaveViewModel,
    navController: NavController
) {
    val estado by viewModel.uiState.collectAsState()

    LaunchedEffect(estado.codigoSolicitado) {
        if (estado.codigoSolicitado) {
            viewModel.navegacionHecha()
            navController.navigate(Rutas.RESTABLECER_CLAVE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Recuperar contraseña",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Ingresa el correo asociado a tu cuenta para generar un código de verificación de 6 dígitos.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        CampoTexto(
            valor = estado.correo,
            onCambio = viewModel::onCorreoChange,
            etiqueta = "Correo electrónico",
            error = estado.errores[CampoCuenta.CORREO],
            ejemplo = "ej: operador@aquasample.cl",
            teclado = KeyboardType.Email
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
            onClick = { viewModel.solicitarCodigo() },
            enabled = !estado.cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Text("SOLICITAR CÓDIGO", fontWeight = FontWeight.Bold)
            }
        }

        TextButton(
            onClick = { navController.navigate(Rutas.RESTABLECER_CLAVE) },
            enabled = !estado.cargando
        ) {
            Text("Ya tengo un código")
        }
    }
}
