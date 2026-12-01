package com.umbral.app.ui.alumno

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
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
)

@Composable
fun AlumnoRoot(usuario: Usuario, onSalir: () -> Unit) {
    val nav = rememberNavController()
    val practica: TandaViewModel = viewModel(factory = TandaViewModel.Factory)
    val pestanas = PESTANAS_ALUMNO + Pestana("agenda", "📅", "Agenda")
    ContenedorConPestanas(nav, pestanas) { mod ->
        NavHost(navController = nav, startDestination = "inicio", modifier = mod) {
            composable("inicio") {
                InicioAlumnoScreen(
                    usuario = usuario,
                    onIrAPractica = { nav.irAPestana("practica") },
                    onCursos = { nav.navigate("cursos") },
                    onIrAHorario = { nav.irAPestana("horario") },
                    onCuenta = { nav.navigate("cuenta") },
                    onSalir = onSalir,
                )
            }
            composable("practica") { TandaScreen(practica) }
            composable("cursos") { CursosAlumnoScreen({ nav.popBackStack() }) { nav.navigate("curso/$it") } }
            composable("curso/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { ruta ->
                Column {
                    TextButton(onClick = { nav.popBackStack() }) { Text("Volver a cursos") }
                    TandaScreen(practica, ruta.arguments?.getLong("id"))
                }
            }
            composable("progreso") {
                Column {
                    TextButton(onClick = { nav.navigate("historial") }) {
                        Text("Historial de prácticas")
                    }
                    ProgresoScreen()
                }
            }
            composable("historial") { HistorialTandasScreen(practica) { nav.popBackStack() } }
            composable("horario") { HorarioScreen() }
            composable("cuenta") { CuentaScreen { nav.popBackStack() } }
            composable("agenda") { AgendaAlumnoScreen() }
        }
    }
}
