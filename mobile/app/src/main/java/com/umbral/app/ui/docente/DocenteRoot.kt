package com.umbral.app.ui.docente

import androidx.compose.runtime.Composable
import com.umbral.app.BuildConfig
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.umbral.app.domain.Usuario
import com.umbral.app.ui.common.CuentaScreen
import com.umbral.app.ui.alumno.HorarioScreen
import com.umbral.app.ui.navegacion.ContenedorConPestanas
import com.umbral.app.ui.navegacion.Pestana

private val PESTANAS_DOCENTE = listOf(
    Pestana("hoy", "🗓️", "Hoy"),
    Pestana("alumnos", "👥", "Alumnos"),
    Pestana("dudas", "💬", "Dudas"),
    Pestana("horario", "📆", "Horario"),
)

@Composable
fun DocenteRoot(usuario: Usuario, onSalir: () -> Unit) {
    val nav = rememberNavController()
    val pestanas = if (BuildConfig.USAR_DEMO) PESTANAS_DOCENTE
        else PESTANAS_DOCENTE + Pestana("practicas", "📈", "Prácticas")
    ContenedorConPestanas(nav, pestanas) { mod ->
        NavHost(navController = nav, startDestination = "hoy", modifier = mod) {
            composable("hoy") { HoyScreen(nombre = usuario.nombre, onSalir = onSalir,
                onCuenta = if (BuildConfig.USAR_DEMO) null else ({ nav.navigate("cuenta") }),
                onAsistenciaQr = { nav.navigate("qr") }) }
            composable("qr") { QrClaseScreen(onVolver = { nav.popBackStack() }) }
            composable("alumnos") { AlumnosScreen() }
            composable("dudas") { DudasScreen() }
            composable("horario") { HorarioScreen() }
            if (!BuildConfig.USAR_DEMO) composable("cuenta") { CuentaScreen { nav.popBackStack() } }
            if (!BuildConfig.USAR_DEMO) composable("practicas") { ActividadPracticasScreen() }
        }
    }
}
