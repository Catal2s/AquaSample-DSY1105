package com.example.aquasample.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.aquasample.BuildConfig
import com.example.aquasample.R
import com.example.aquasample.ui.navigation.Rutas
import com.example.aquasample.viewmodel.LoginViewModel

@Composable
fun LoginScreen(loginViewModel: LoginViewModel, navController: NavController) {
    val estado by loginViewModel.uiState.collectAsState()
    val ingresar = { loginViewModel.iniciarSesion() }

    // El login responde de forma asíncrona: cuando hay usuario (login correcto o sesión
    // restaurada al abrir la app) se navega a la pantalla inicial de su perfil.
    // Se saca Login de la pila para que "atrás" no vuelva al login.
    val usuario = estado.usuarioActual
    LaunchedEffect(usuario) {
        if (usuario != null) {
            navController.navigate(Rutas.inicioDe(usuario.rol)) {
                popUpTo(Rutas.LOGIN) { inclusive = true }
            }
        }
    }

    // Mientras se lee la sesión guardada no se muestra el formulario.
    if (estado.restaurando || usuario != null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(32.dp))
        Text(
            text = "Iniciar sesión",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = estado.usuario,
            onValueChange = loginViewModel::onUsuarioChange,
            label = { Text("Usuario o correo") },
            isError = estado.error != null,
            enabled = !estado.cargando,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = estado.clave,
            onValueChange = loginViewModel::onClaveChange,
            label = { Text("Contraseña") },
            isError = estado.error != null,
            supportingText = estado.error?.let { { Text(it) } },
            enabled = !estado.cargando,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { ingresar() }),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { ingresar() },
            enabled = !estado.cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Text("INGRESAR", fontWeight = FontWeight.Bold)
            }
        }

        TextButton(
            onClick = { navController.navigate(Rutas.RECUPERAR_CLAVE) },
            enabled = !estado.cargando
        ) {
            Text("¿Olvidaste tu contraseña?")
        }

        TextButton(
            onClick = { navController.navigate(Rutas.REGISTRO) },
            enabled = !estado.cargando
        ) {
            Text("Crear cuenta nueva")
        }

        // Usuarios demo y su clave: solo en debug. En la release el texto ni siquiera
        // está en la APK (el recurso solo tiene contenido en src/debug).
        val avisoPrueba = stringResource(R.string.aviso_usuarios_prueba)
        if (BuildConfig.DEBUG && avisoPrueba.isNotBlank()) {
            Text(
                text = avisoPrueba,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
