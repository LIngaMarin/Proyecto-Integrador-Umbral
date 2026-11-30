package com.umbral.app.ui.alumno

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import com.umbral.app.BuildConfig
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.umbral.app.domain.Usuario
import com.umbral.app.ui.navegacion.ContenedorConPestanas
import com.umbral.app.ui.navegacion.Pestana
import com.umbral.app.ui.navegacion.irAPestana

private val PESTANAS_ALUMNO = listOf(
    Pestana("inicio", "🏠", "Inicio"),
    Pestana("practica", "✏️", "Práctica"),
    Pestana("progreso", "📈", "Progreso"),
    Pestana("horario", "🗓️", "Horario"),
)

/** Contenedor del alumno con navegación bloqueada durante una práctica activa. */
@Composable
fun AlumnoRoot(usuario: Usuario, onSalir: () -> Unit) {
    val nav = rememberNavController()
    val practica: TandaViewModel? = if (BuildConfig.USAR_DEMO) null else viewModel(factory = TandaViewModel.Factory)
    val activa = practica?.estado?.collectAsStateWithLifecycle()?.value?.tanda?.pregunta != null
    val ruta = nav.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(activa, ruta) {
        if (activa && ruta != null && ruta != "practica") nav.irAPestana("practica")
    }
    val pestanas = if (BuildConfig.USAR_DEMO) PESTANAS_ALUMNO
        else PESTANAS_ALUMNO + Pestana("agenda", "📅", "Agenda")
    ContenedorConPestanas(nav, pestanas, mostrarPestanas = !activa) { mod ->
        NavHost(navController = nav, startDestination = "inicio", modifier = mod) {
            composable("inicio") {
                InicioAlumnoScreen(
                    usuario = usuario,
                    onIrAPractica = { nav.irAPestana("practica") },
                    onSalir = onSalir,
                )
            }
            composable("practica") {
                if (practica == null) PracticaScreen() else TandaScreen(practica)
            }
            composable("progreso") { ProgresoScreen() }
            composable("horario") { HorarioScreen() }
            if (!BuildConfig.USAR_DEMO) composable("agenda") { AgendaAlumnoScreen() }
        }
    }
    BackHandler(enabled = activa) { /* La práctica se reanuda si se cierra la aplicación. */ }
}
