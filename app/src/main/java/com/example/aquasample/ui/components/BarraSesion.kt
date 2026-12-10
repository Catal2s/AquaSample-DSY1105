package com.example.aquasample.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.aquasample.R
import com.example.aquasample.model.Usuario
import com.example.aquasample.ui.navigation.Rutas

/**
 * Qué muestra la barra superior en cada pantalla. Son funciones puras (sin Compose)
 * para poder probarlas con pruebas unitarias.
 */
object ReglasBarraSesion {

    /** Pantallas principales: muestran quién inició sesión y el botón para cerrarla. */
    val PRINCIPALES = setOf(Rutas.INICIO, Rutas.BANDEJA, Rutas.HISTORIAL, Rutas.DASHBOARD)

    /** Pantallas que se abren desde otra y tienen flecha para volver. */
    private val CON_VOLVER = setOf(
        Rutas.CONTEO, Rutas.RESUMEN, Rutas.DETALLE,
        Rutas.PERFIL, Rutas.REGISTRO, Rutas.RECUPERAR_CLAVE, Rutas.RESTABLECER_CLAVE
    )

    fun titulo(ruta: String): String = when (ruta) {
        Rutas.NUEVA_MUESTRA -> "Nueva muestra"
        Rutas.CONTEO -> "Conteo"
        Rutas.RESUMEN -> "Resumen"
        Rutas.HISTORIAL -> "Historial"
        Rutas.BANDEJA -> "Bandeja de revisión"
        Rutas.DASHBOARD -> "Dashboard"
        Rutas.DETALLE -> "Detalle de muestra"
        Rutas.ADMINISTRACION -> "Administración"
        Rutas.PERFIL -> "Mi perfil"
        Rutas.REGISTRO -> "Crear cuenta"
        Rutas.RECUPERAR_CLAVE, Rutas.RESTABLECER_CLAVE -> "Recuperar contraseña"
        else -> "AquaSample"
    }

    fun conVolver(ruta: String): Boolean = ruta in CON_VOLVER

    /**
     * La sesión (nombre, rol y cerrar sesión) se ve en las pantallas principales y en la
     * de inicio del rol (por ejemplo Administración), solo si hay alguien conectado.
     */
    fun muestraSesion(ruta: String, rutaInicio: String, usuario: Usuario?): Boolean =
        usuario != null && ruta != Rutas.LOGIN && (ruta in PRINCIPALES || ruta == rutaInicio)

    /** "Analista Demo · Analista de datos". Si no hay nombre completo, usa el nombre de usuario. */
    fun textoUsuario(usuario: Usuario): String {
        val nombre = usuario.nombre.trim().ifEmpty { usuario.usuario.trim() }.ifEmpty { usuario.id }
        return "$nombre · ${usuario.rol.etiqueta}"
    }
}

/**
 * Barra superior común a todas las pantallas. En las principales muestra el nombre y el
 * rol del usuario, el botón de perfil (solo si [onPerfil] no es null, es decir, si la
 * pantalla de perfil ya existe) y el de cerrar sesión.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSesion(
    rutaActual: String,
    rutaInicio: String,
    usuario: Usuario?,
    onVolver: () -> Unit,
    onCerrarSesion: () -> Unit,
    onPerfil: (() -> Unit)?
) {
    val conSesion = ReglasBarraSesion.muestraSesion(rutaActual, rutaInicio, usuario)
    TopAppBar(
        title = {
            Column {
                Text(ReglasBarraSesion.titulo(rutaActual), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (conSesion && usuario != null) {
                    Text(
                        text = ReglasBarraSesion.textoUsuario(usuario),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (ReglasBarraSesion.conVolver(rutaActual)) {
                IconButton(onClick = onVolver) {
                    Icon(painterResource(R.drawable.ic_volver), contentDescription = "Volver")
                }
            }
        },
        actions = {
            if (conSesion) {
                if (onPerfil != null) {
                    IconButton(onClick = onPerfil) {
                        Icon(painterResource(R.drawable.ic_perfil), contentDescription = "Mi perfil")
                    }
                }
                IconButton(onClick = onCerrarSesion) {
                    Icon(painterResource(R.drawable.ic_cerrar_sesion), contentDescription = "Cerrar sesión")
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}
