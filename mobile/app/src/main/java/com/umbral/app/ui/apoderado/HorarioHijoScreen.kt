package com.umbral.app.ui.apoderado

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.umbral.app.UmbralApplication
import com.umbral.app.data.remote.aDominio
import com.umbral.app.domain.Clase
import com.umbral.app.domain.Hijo
import com.umbral.app.ui.alumno.HorarioContenido
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.theme.Fondo
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

@Composable
fun HorarioHijoScreen(hijos: List<Hijo>, hijoId: Int, elegir: (Int) -> Unit) {
    if (hijoId <= 0) {
        Text("No tienes un alumno seleccionado.")
        return
    }
    val app = (LocalContext.current.applicationContext as UmbralApplication).container
    var recarga by remember { mutableIntStateOf(0) }
    var clases by remember(hijoId) { mutableStateOf<List<Clase>>(emptyList()) }
    var error by remember(hijoId) { mutableStateOf<String?>(null) }
    var cargando by remember(hijoId) { mutableStateOf(true) }
    LaunchedEffect(hijoId, recarga) {
        cargando = true
        error = null
        try {
            clases = app.api.horarioHijo(hijoId).map { it.aDominio() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is HttpException && e.code() == 401) app.cerrarSesion()
            error = "No se pudo cargar el horario."
        } finally {
            cargando = false
        }
    }
    val hijo = hijos.firstOrNull { it.id == hijoId }
    Column(Modifier.fillMaxSize().background(Fondo)) {
        Encabezado("Horario", hijo?.let { "Clases de ${it.nombre}" } ?: "Elige un hijo")
        SelectorHijos(hijos, hijoId, elegir, Modifier.padding(vertical = 12.dp))
        HorarioContenido(clases, cargando, error, { recarga++ }, Modifier.weight(1f), conEncabezado = false)
    }
}
