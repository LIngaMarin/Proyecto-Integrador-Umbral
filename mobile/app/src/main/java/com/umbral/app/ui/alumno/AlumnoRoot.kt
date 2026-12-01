package com.umbral.app.ui.alumno

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.BuildConfig
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.umbral.app.domain.Usuario
import com.umbral.app.ui.common.CuentaScreen
import com.umbral.app.ui.navegacion.ContenedorConPestanas
import com.umbral.app.ui.navegacion.Pestana
import com.umbral.app.ui.navegacion.irAPestana

private val PESTANAS_ALUMNO = listOf(
    Pestana("inicio", "🏠", "Inicio"),
    Pestana("practica", "✏️", "Práctica"),
    Pestana("progreso", "📈", "Progreso"),
    Pestana("horario", "🗓️", "Horario"),
    Pestana("mas", "➕", "Más"),
)

@Composable
fun AlumnoRoot(usuario: Usuario, onSalir: () -> Unit) {
    val nav = rememberNavController()
    val practica: TandaViewModel? = if (BuildConfig.USAR_DEMO) null else viewModel(factory = TandaViewModel.Factory)
    // La agenda (solo con Spring) vive dentro de "Más" para no pasar de 5 pestañas.
    val pestanas = PESTANAS_ALUMNO
    ContenedorConPestanas(nav, pestanas) { mod ->
        NavHost(navController = nav, startDestination = "inicio", modifier = mod) {
            composable("inicio") {
                InicioAlumnoScreen(
                    usuario = usuario,
                    onIrAPractica = { nav.irAPestana("practica") },
                    onIrAHorario = { nav.irAPestana("horario") },
                    onCuenta = if (BuildConfig.USAR_DEMO) null else ({ nav.navigate("cuenta") }),
                    onSalir = onSalir,
                )
            }
            composable("practica") {
                if (practica == null) PracticaScreen() else TandaScreen(practica)
            }
            composable("progreso") { ProgresoScreen() }
            composable("horario") { HorarioScreen() }
            if (!BuildConfig.USAR_DEMO) composable("cuenta") { CuentaScreen { nav.popBackStack() } }
            if (!BuildConfig.USAR_DEMO) composable("agenda") { AgendaAlumnoScreen() }
            composable("mas") {
                MasAlumnoScreen(
                    onAsistencia = { nav.navigate("asistencia-qr") },
                    onSimulacro = { nav.navigate("simulacro") },
                    onDudas = { nav.navigate("mis-dudas") },
                    onAgenda = if (BuildConfig.USAR_DEMO) null else ({ nav.navigate("agenda") }),
                )
            }
            composable("asistencia-qr") { MarcarAsistenciaScreen(onVolver = { nav.popBackStack() }) }
            composable("simulacro") { SimulacroCronometroScreen(onVolver = { nav.popBackStack() }) }
            composable("mis-dudas") { MisDudasScreen(onVolver = { nav.popBackStack() }) }
        }
    }
}
