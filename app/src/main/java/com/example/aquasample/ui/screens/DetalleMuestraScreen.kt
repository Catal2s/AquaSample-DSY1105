package com.example.aquasample.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aquasample.model.EstadoRevision
import com.example.aquasample.model.Accion
import com.example.aquasample.ui.components.BotonEliminarMuestra
import com.example.aquasample.ui.components.EstadoVacio
import com.example.aquasample.ui.components.EtiquetaEstado
import com.example.aquasample.ui.components.FilaDato
import com.example.aquasample.ui.components.TarjetaCondicionesMarinas
import com.example.aquasample.viewmodel.LoginViewModel
import com.example.aquasample.viewmodel.MAX_COMENTARIO
import com.example.aquasample.viewmodel.MuestraViewModel
import com.example.aquasample.viewmodel.errorDeComentario
import com.example.aquasample.ui.components.FotoMuestra

/**
 * Detalle de una muestra, al tocarla en Inicio, Historial o la bandeja del supervisor.
 * Recibe solo el id (viene en la ruta) y busca la muestra en la lista del ViewModel,
 * así que si el supervisor cambia el estado, el detalle se actualiza solo.
 */
@Composable
fun DetalleMuestraScreen(
    idMuestra: Int,
    muestraViewModel: MuestraViewModel,
    loginViewModel: LoginViewModel
) {
    val muestras by muestraViewModel.muestras.collectAsState()
    val loginEstado by loginViewModel.uiState.collectAsState()
    val usuario = loginEstado.usuarioActual
    val perfil = usuario?.rol?.perfil
    val muestra = muestras.find { it.id == idMuestra }

    if (muestra == null) {
        EstadoVacio(
            titulo = "Muestra no encontrada",
            mensaje = "No existe una muestra con el número #$idMuestra."
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Muestra #${muestra.id}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            EtiquetaEstado(muestra.estado)
        }

        FotoMuestra(muestra.fotoUri)

        SeccionDetalle("Ubicación y fecha") {
            FilaDato("Centro", muestra.centro.nombre)
            FilaDato("Tren", muestra.tren.nombre)
            FilaDato("Línea", muestra.linea.nombre)
            FilaDato("Fecha", muestra.fecha)
            FilaDato("Hora", muestra.hora)
            FilaDato("Tramo", "${muestra.tramoMetros} m")
        }

        SeccionDetalle("Conteo") {
            FilaDato("Individuos", muestra.conteo.individuos.toString())
            if (muestra.conteo.asistidoPorFoto) {
                FilaDato("Método", "Asistido por foto (${muestra.conteo.marcasRegistradas} marcas)")
            } else {
                FilaDato("Método", "Conteo manual")
            }
            FilaDato("Calibre promedio", muestra.conteo.calibrePromedioMm?.let { "$it mm" } ?: "No registrado")
            FilaDato("Observaciones", muestra.observaciones.ifBlank { "Sin observaciones" })
        }

        SeccionDetalle("Registro y revisión") {
            FilaDato("Operador", muestra.operador.nombre)
            FilaDato("Estado", muestra.estado.etiqueta)
            FilaDato("Sincronización", muestra.estadoSync.etiqueta)
            muestra.mensajeSync?.let { FilaDato("Motivo", it) }
            FilaDato("Comentario", muestra.comentarioSupervisor?.ifBlank { null } ?: "Sin comentarios del supervisor")
        }

        TarjetaCondicionesMarinas(muestra)

        // Quien revisa (supervisor): aprueba o pide corrección de las muestras que esperan revisión.
        val porRevisar = muestra.estado == EstadoRevision.PENDIENTE || muestra.estado == EstadoRevision.CORREGIDO
        if (usuario != null && perfil?.puede(Accion.REVISAR_MUESTRA) == true && porRevisar) {
            PanelRevision(
                onAprobar = { muestraViewModel.aprobar(muestra.id, usuario.rol) },
                onSolicitarCorreccion = { comentario ->
                    muestraViewModel.solicitarCorreccion(muestra.id, comentario, usuario.rol)
                }
            )
        }

        // Quien registra (operador): avisa que corrigió una de sus muestras observadas.
        if (usuario != null && perfil?.puede(Accion.REGISTRAR_MUESTRA) == true &&
            muestra.operador.id == usuario.id &&
            muestra.estado == EstadoRevision.OBSERVADO
        ) {
            Button(
                onClick = { muestraViewModel.marcarCorregida(muestra.id, usuario.rol) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Marcar como corregida")
            }
        }

        if (usuario != null && perfil?.puede(Accion.ELIMINAR_MUESTRA) == true) {
            BotonEliminarMuestra(muestra.id, onEliminar = { muestraViewModel.eliminar(muestra.id, usuario.rol) })
        }
    }
}

/**
 * Acciones del supervisor (wireframe 4): aprobar la muestra o pedir una corrección.
 * Para pedir una corrección el comentario es obligatorio. Si está vacío o es muy largo, se muestra un mensaje.
 */
@Composable
private fun PanelRevision(
    onAprobar: () -> Unit,
    onSolicitarCorreccion: (String) -> Unit
) {
    var comentario by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Revisión del supervisor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            HorizontalDivider()
            OutlinedTextField(
                value = comentario,
                onValueChange = {
                    comentario = it
                    error = null
                },
                label = { Text("Comentario para el operador") },
                isError = error != null,
                supportingText = { Text(error ?: "${comentario.trim().length}/$MAX_COMENTARIO") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    error = errorDeComentario(comentario, obligatorio = false)
                    if (error == null) onAprobar()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Aprobar muestra")
            }
            OutlinedButton(
                onClick = {
                    error = errorDeComentario(comentario, obligatorio = true)
                    if (error == null) onSolicitarCorreccion(comentario)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Solicitar corrección")
            }
        }
    }
}

/** Card con un título y sus filas de datos. */
@Composable
private fun SeccionDetalle(titulo: String, contenido: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            HorizontalDivider()
            contenido()
        }
    }
}
