package com.example.aquasample.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.example.aquasample.data.FotoStorage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Muestra la foto guardada en [ruta], o un recuadro con "Sin foto" si no hay. */
@Composable
fun FotoMuestra(ruta: String?, modifier: Modifier = Modifier) {
    var fallo by remember(ruta) { mutableStateOf(false) }
    // Zoom: escala actual y desplazamiento de la foto. Se reinician si cambia la ruta.
    var escala by remember(ruta) { mutableFloatStateOf(1f) }
    var desplazamiento by remember(ruta) { mutableStateOf(Offset.Zero) }
    val estadoZoom = rememberTransformableState { cambioZoom, cambioPan, _ ->
        escala = (escala * cambioZoom).coerceIn(1f, 5f)
        // Solo se puede arrastrar la foto cuando está ampliada.
        desplazamiento = if (escala > 1f) desplazamiento + cambioPan else Offset.Zero
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (ruta != null && !fallo) {
            AsyncImage(
                model = File(ruta),
                contentDescription = "Foto de la muestra",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .transformable(estadoZoom, canPan = { escala > 1f })
                    .graphicsLayer {
                        scaleX = escala
                        scaleY = escala
                        translationX = desplazamiento.x
                        translationY = desplazamiento.y
                    },
                onError = { fallo = true }
            )
        } else {
            Text(
                text = if (ruta == null) "Sin foto" else "No se pudo cargar la foto",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Bloque para adjuntar la foto de la muestra: vista previa y botones. */
@Composable
fun SelectorFoto(
    ruta: String?,
    onFotoCambiada: (String?) -> Unit,
    error: String?,
    modifier: Modifier = Modifier
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()

    // Galería: el sistema abre su selector y devuelve la imagen elegida (o null si cancela).
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            alcance.launch {
                val rutaCopia = withContext(Dispatchers.IO) {
                    FotoStorage.copiarDesdeGaleria(contexto, uri)
                }
                if (rutaCopia != null) {
                    FotoStorage.borrar(ruta)
                    onFotoCambiada(rutaCopia)
                }
            }
        }
    }

    // Ruta del archivo donde la cámara va a dejar la foto. Va en rememberSaveable porque
    // Android puede destruir la pantalla mientras la app de cámara está abierta.
    var rutaPendiente by rememberSaveable { mutableStateOf<String?>(null) }

    // Cámara: el resultado es true (se tomó la foto) o false (se canceló).
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { seTomoFoto ->
        val pendiente = rutaPendiente
        if (seTomoFoto && pendiente != null) {
            FotoStorage.borrar(ruta)
            onFotoCambiada(pendiente)
        } else {
            FotoStorage.borrar(pendiente)
        }
        rutaPendiente = null
    }

    var avisoCamara by remember { mutableStateOf<String?>(null) }
    var mostrarCamaraX by rememberSaveable { mutableStateOf(false) }

    // Cámara del sistema: respaldo si CameraX no puede abrirse o si se rechaza el permiso.
    val lanzarCamaraSistema: () -> Unit = {
        try {
            val archivo = FotoStorage.crearArchivo(contexto)
            rutaPendiente = archivo.absolutePath
            avisoCamara = null
            camara.launch(FotoStorage.uriParaCamara(contexto, archivo))
        } catch (e: Exception) {
            avisoCamara = "No hay una app de cámara disponible en este teléfono."
        }
    }

    val pedirPermisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) mostrarCamaraX = true else lanzarCamaraSistema()
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Foto de la muestra",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        FotoMuestra(ruta)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        mostrarCamaraX = true
                    } else {
                        pedirPermisoCamara.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("TOMAR FOTO")
            }
            OutlinedButton(
                onClick = {
                    galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("GALERÍA")
            }
        }

        if (ruta != null) {
            TextButton(onClick = {
                FotoStorage.borrar(ruta)
                onFotoCambiada(null)
            }) {
                Text("Quitar foto")
            }
        }

        (avisoCamara ?: error)?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (mostrarCamaraX) {
        Dialog(
            onDismissRequest = { mostrarCamaraX = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize()) {
                CamaraCaptura(
                    onFotoTomada = { archivo ->
                        mostrarCamaraX = false
                        FotoStorage.borrar(ruta)
                        onFotoCambiada(archivo.absolutePath)
                    },
                    onCerrar = { mostrarCamaraX = false },
                    onUsarCamaraSistema = {
                        mostrarCamaraX = false
                        lanzarCamaraSistema()
                    }
                )
            }
        }
    }
}