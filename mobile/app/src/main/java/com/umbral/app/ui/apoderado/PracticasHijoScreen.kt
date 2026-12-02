package com.umbral.app.ui.apoderado

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.umbral.app.UmbralApplication
import com.umbral.app.data.remote.ResumenPracticasHijoDto
import com.umbral.app.domain.Hijo
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.common.Tarjeta
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

@Composable
fun PracticasHijoScreen(hijos: List<Hijo>, hijoId: Int?, elegir: (Int) -> Unit) {
    val app = (LocalContext.current.applicationContext as UmbralApplication).container
    var recarga by remember { mutableStateOf(0) }
    var resumen by remember(hijoId) { mutableStateOf<ResumenPracticasHijoDto?>(null) }
    var error by remember(hijoId) { mutableStateOf(false) }

    LaunchedEffect(hijoId, recarga) {
        if (hijoId == null || hijoId <= 0) return@LaunchedEffect
        error = false
        try {
            resumen = app.api.resumenPracticasHijo(hijoId)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            if (ex is HttpException && ex.code() == 401) app.cerrarSesion()
            error = true
        }
    }
    val hijo = hijos.firstOrNull { it.id == hijoId }
    Column(Modifier.fillMaxSize().background(Fondo)) {
        Encabezado("Prácticas", hijo?.let { "Avance de ${it.nombre}" } ?: "Elige un hijo")
        if (hijoId == null || hijoId <= 0) {
            Text("No tienes un alumno seleccionado.", Modifier.padding(16.dp))
            return@Column
        }
        SelectorHijos(hijos, hijoId, elegir, Modifier.padding(vertical = 12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val datos = resumen
            when {
                error -> ErrorConReintento("No se pudo cargar el resumen.", { recarga++ })
                datos == null -> CircularProgressIndicator()
                else -> Tarjeta(Modifier.fillMaxWidth()) {
                    Text("${datos.intentos} respuestas enviadas")
                    Text("${datos.aciertos} aciertos")
                }
            }
        }
    }
}
