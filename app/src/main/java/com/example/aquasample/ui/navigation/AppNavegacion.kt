package com.example.aquasample.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.aquasample.R
import com.example.aquasample.model.Accion
import com.example.aquasample.model.PerfilRol
import com.example.aquasample.ui.components.BarraSesion
import com.example.aquasample.ui.screens.AdministracionScreen
import com.example.aquasample.ui.screens.BandejaSupervisorScreen
import com.example.aquasample.ui.screens.ConteoScreen
import com.example.aquasample.ui.screens.DashboardScreen
import com.example.aquasample.ui.screens.DetalleMuestraScreen
import com.example.aquasample.ui.screens.HistorialScreen
import com.example.aquasample.ui.screens.InicioScreen
import com.example.aquasample.ui.screens.LoginScreen
import com.example.aquasample.ui.screens.NuevaMuestraScreen
import com.example.aquasample.ui.screens.PerfilScreen
import com.example.aquasample.ui.screens.RecuperarClaveScreen
import com.example.aquasample.ui.screens.RegistroScreen
import com.example.aquasample.ui.screens.RestablecerClaveScreen
import com.example.aquasample.ui.screens.ResumenScreen
import com.example.aquasample.viewmodel.HistorialViewModel
import com.example.aquasample.viewmodel.LoginViewModel
import com.example.aquasample.viewmodel.MuestraViewModel
import com.example.aquasample.viewmodel.RecuperarClaveViewModel

/**
 * Pantalla principal: Scaffold con TopAppBar, NavigationBar y el NavHost.
 *
 * Los ViewModels se crean una sola vez aquí, arriba del NavHost, para que
 * Nueva muestra, Conteo y Resumen compartan el mismo formulario.
 */
@Composable
fun AquaSampleApp() {
    val navController = rememberNavController()
    val loginViewModel: LoginViewModel = viewModel()
    val muestraViewModel: MuestraViewModel = viewModel()
    val historialViewModel: HistorialViewModel = viewModel()

    val loginEstado by loginViewModel.uiState.collectAsState()
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route ?: Rutas.LOGIN
    val sesionIniciada = loginEstado.sesionIniciada
    val rol = loginEstado.usuarioActual?.rol
    // Pantalla de inicio de cada perfil: es la base de la pila al cambiar de pestaña.
    val rutaInicio = Rutas.inicioDe(rol)
    // El botón de perfil aparece solo cuando la pantalla Perfil está en el NavHost.
    // (El grafo existe recién cuando hay una pantalla en la pila.)
    val hayPerfil = entradaActual != null && navController.graph.findNode(Rutas.PERFIL) != null

    // Si la sesión se cierra sola (token vencido, 401 o cuenta bloqueada), se vuelve al login.
    // "Cerrar sesión" ya navega por su cuenta, así que en ese caso la ruta ya es LOGIN.
    LaunchedEffect(sesionIniciada) {
        val ruta = navController.currentDestination?.route
        if (!sesionIniciada && ruta != null && ruta != Rutas.LOGIN) {
            muestraViewModel.nuevaMuestra()
            historialViewModel.limpiarFiltros()
            navController.navigate(Rutas.LOGIN) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    val cerrarSesion = {
        loginViewModel.cerrarSesion()
        muestraViewModel.nuevaMuestra()
        historialViewModel.limpiarFiltros()
        navController.navigate(Rutas.LOGIN) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }

    Scaffold(
        topBar = {
            BarraSesion(
                rutaActual = rutaActual,
                rutaInicio = rutaInicio,
                usuario = loginEstado.usuarioActual,
                onVolver = { navController.popBackStack() },
                onPerfil = if (hayPerfil) {
                    { navController.navigate(Rutas.PERFIL) { launchSingleTop = true } }
                } else null,
                onCerrarSesion = cerrarSesion
            )
        },
        bottomBar = {
            // Cada pestaña aparece según los permisos del perfil (ver BarraNavegacion).
            if (sesionIniciada && rutaActual != Rutas.LOGIN && rol != null) {
                BarraNavegacion(
                    rutaActual = rutaActual,
                    perfil = rol.perfil,
                    onInicio = {
                        navController.navigate(rutaInicio) {
                            popUpTo(rutaInicio)
                            launchSingleTop = true
                        }
                    },
                    onNuevaMuestra = { navController.abrirNuevaMuestra(muestraViewModel) },
                    onHistorial = {
                        navController.navigate(Rutas.HISTORIAL) {
                            popUpTo(rutaInicio)
                            launchSingleTop = true
                        }
                    },
                    onDashboard = {
                        navController.navigate(Rutas.DASHBOARD) {
                            popUpTo(rutaInicio)
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Rutas.LOGIN,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Rutas.LOGIN) { LoginScreen(loginViewModel, navController) }
            composable(Rutas.REGISTRO) { RegistroScreen(loginViewModel, navController) }
            composable(Rutas.RECUPERAR_CLAVE) { entrada ->
                val recuperarViewModel: RecuperarClaveViewModel = viewModel(entrada)
                RecuperarClaveScreen(recuperarViewModel, navController)
            }
            composable(Rutas.RESTABLECER_CLAVE) { entrada ->
                val entradaPadre = remember(entrada) {
                    navController.getBackStackEntry(Rutas.RECUPERAR_CLAVE)
                }
                val recuperarViewModel: RecuperarClaveViewModel = viewModel(entradaPadre)
                RestablecerClaveScreen(recuperarViewModel, navController)
            }
            composable(Rutas.PERFIL) { PerfilScreen(onCerrarSesion = cerrarSesion) }
            composable(Rutas.ADMINISTRACION) { AdministracionScreen() }
            composable(Rutas.INICIO) { InicioScreen(loginViewModel, muestraViewModel, navController) }
            composable(Rutas.NUEVA_MUESTRA) { NuevaMuestraScreen(muestraViewModel, navController) }
            composable(Rutas.CONTEO) { ConteoScreen(muestraViewModel, navController) }
            composable(Rutas.RESUMEN) { ResumenScreen(loginViewModel, muestraViewModel, navController) }
            composable(Rutas.HISTORIAL) { HistorialScreen(loginViewModel, historialViewModel, navController) }
            composable(Rutas.BANDEJA) { BandejaSupervisorScreen(loginViewModel, muestraViewModel, navController) }
            composable(Rutas.DASHBOARD) { DashboardScreen(muestraViewModel) }
            composable(
                route = Rutas.DETALLE,
                arguments = listOf(navArgument(Rutas.ARG_ID_MUESTRA) { type = NavType.IntType })
            ) { entrada ->
                val idMuestra = entrada.arguments?.getInt(Rutas.ARG_ID_MUESTRA) ?: 0
                DetalleMuestraScreen(idMuestra, muestraViewModel, loginViewModel)
            }
        }
    }
}

/**
 * Abre el formulario de Nueva muestra. Solo lo limpia si la muestra anterior
 * ya se envió, así no se pierde un borrador al cambiar de pestaña.
 */
fun NavController.abrirNuevaMuestra(muestraViewModel: MuestraViewModel) {
    if (muestraViewModel.uiState.value.muestraEnviada != null) muestraViewModel.nuevaMuestra()
    navigate(Rutas.NUEVA_MUESTRA) {
        popUpTo(Rutas.INICIO)
        launchSingleTop = true
    }
}

@Composable
private fun BarraNavegacion(
    rutaActual: String,
    perfil: PerfilRol,
    onInicio: () -> Unit,
    onNuevaMuestra: () -> Unit,
    onHistorial: () -> Unit,
    onDashboard: () -> Unit
) {
    val registra = perfil.puede(Accion.REGISTRAR_MUESTRA)
    NavigationBar {
        // Quien registra tiene Inicio; quien revisa, su Bandeja; quien gestiona usuarios,
        // Administración. El analista parte directo en Dashboard.
        if (registra || perfil.puede(Accion.REVISAR_MUESTRA)) {
            ItemBarra(
                texto = if (registra) "Inicio" else "Bandeja",
                icono = if (registra) R.drawable.ic_inicio else R.drawable.ic_bandeja,
                seleccionado = rutaActual == Rutas.INICIO || rutaActual == Rutas.BANDEJA,
                onClick = onInicio
            )
        } else if (perfil.puede(Accion.GESTIONAR_USUARIOS)) {
            ItemBarra(
                texto = "Usuarios",
                icono = R.drawable.ic_perfil,
                seleccionado = rutaActual == Rutas.ADMINISTRACION,
                onClick = onInicio
            )
        }
        if (registra) {
            ItemBarra(
                texto = "Nueva muestra",
                icono = R.drawable.ic_agregar,
                seleccionado = rutaActual in Rutas.FLUJO_MUESTRA,
                onClick = onNuevaMuestra
            )
        }
        if (perfil.puede(Accion.CONSULTAR_HISTORIAL)) {
            ItemBarra(
                texto = "Historial",
                icono = R.drawable.ic_historial,
                seleccionado = rutaActual == Rutas.HISTORIAL,
                onClick = onHistorial
            )
        }
        ItemBarra(
            texto = "Dashboard",
            icono = R.drawable.ic_dashboard,
            seleccionado = rutaActual == Rutas.DASHBOARD,
            onClick = onDashboard
        )
    }
}

@Composable
private fun RowScope.ItemBarra(
    texto: String,
    @DrawableRes icono: Int,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = seleccionado,
        onClick = onClick,
        icon = { Icon(painterResource(icono), contentDescription = null) },
        label = { Text(texto) }
    )
}
