package com.example.aquasample.ui.components

import androidx.activity.compose.LocalActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.aquasample.data.FotoStorage
import java.io.File

/**
 * Vista previa de CameraX con su botón de captura.
 *
 * Si CameraX no puede iniciarse, muestra un aviso y ofrece [onUsarCamaraSistema]:
 * así la app nunca se queda sin poder tomar la foto.
 */
@Composable
fun CamaraCaptura(
    onFotoTomada: (File) -> Unit,
    onCerrar: () -> Unit,
    onUsarCamaraSistema: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contexto = LocalContext.current
    val cicloVida = LocalActivity.current as? LifecycleOwner
    val ejecutor = remember(contexto) { ContextCompat.getMainExecutor(contexto) }

    var imagenCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var vistaPrevia by remember { mutableStateOf<PreviewView?>(null) }
    var previewCameraX by remember { mutableStateOf<Preview?>(null) }
    var proveedor by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var capturando by remember { mutableStateOf(false) }

    DisposableEffect(cicloVida) {
        if (cicloVida == null) {
            error = "No se pudo acceder al ciclo de vida de la pantalla."
            onDispose { }
        } else {
            val futuro = ProcessCameraProvider.getInstance(contexto)
            futuro.addListener({
                try {
                    val proveedorListo = futuro.get()
                    proveedor = proveedorListo
                    val preview = Preview.Builder().build().also { vista ->
                        vistaPrevia?.let { vista.surfaceProvider = it.surfaceProvider }
                    }
                    val captura = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    proveedorListo.unbindAll()
                    proveedorListo.bindToLifecycle(
                        cicloVida,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        captura
                    )
                    previewCameraX = preview
                    imagenCapture = captura
                } catch (e: Exception) {
                    error = "No se pudo iniciar CameraX. Puedes usar la cámara del sistema."
                }
            }, ejecutor)

            onDispose { runCatching { proveedor?.unbindAll() } }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }.also { vista ->
                    vistaPrevia = vista
                    previewCameraX?.surfaceProvider = vista.surfaceProvider
                }
            },
            update = { vista ->
                vistaPrevia = vista
                previewCameraX?.surfaceProvider = vista.surfaceProvider
            },
            modifier = Modifier.fillMaxSize()
        )

        val mensaje = error
        if (mensaje == null) {
            Button(
                onClick = {
                    val captura = imagenCapture ?: return@Button
                    val archivo = FotoStorage.crearArchivo(contexto)
                    capturando = true
                    captura.takePicture(
                        ImageCapture.OutputFileOptions.Builder(archivo).build(),
                        ejecutor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(resultados: ImageCapture.OutputFileResults) {
                                capturando = false
                                onFotoTomada(archivo)
                            }

                            override fun onError(excepcion: ImageCaptureException) {
                                capturando = false
                                FotoStorage.borrar(archivo.absolutePath)
                                error = "No se pudo guardar la foto. Intenta de nuevo."
                            }
                        }
                    )
                },
                enabled = imagenCapture != null && !capturando,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .size(72.dp)
            ) {
                Text(if (capturando) "..." else "●", style = MaterialTheme.typography.headlineSmall)
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(mensaje, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onUsarCamaraSistema) {
                    Text("Usar cámara del sistema")
                }
            }
        }

        TextButton(
            onClick = onCerrar,
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
        ) {
            Text("Cerrar", color = Color.White)
        }
    }
}
