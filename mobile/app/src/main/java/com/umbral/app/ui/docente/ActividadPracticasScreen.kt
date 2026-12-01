package com.umbral.app.ui.docente

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.umbral.app.data.remote.ActividadPracticaDto
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.UmbralApplication
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

@Composable
fun ActividadPracticasScreen() {
    val app = (LocalContext.current.applicationContext as UmbralApplication).container
    var anterior by remember { mutableStateOf(false) }
    var recarga by remember { mutableStateOf(0) }
    var alumnos by remember { mutableStateOf<List<ActividadPracticaDto>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(anterior, recarga) {
        cargando = true
        error = false
        try {
            alumnos = app.api.actividadPracticas(if (anterior) lunesAnterior() else null)
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            if (ex is HttpException && ex.code() == 401) app.cerrarSesion()
            error = true
        } finally {
            cargando = false
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { TituloSeccion("Actividad de prácticas") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!anterior, { anterior = false }, { Text("Esta semana") })
                FilterChip(anterior, { anterior = true }, { Text("Semana anterior") })
            }
        }
        when {
            cargando -> item { CircularProgressIndicator() }
            error -> item { ErrorConReintento("No se pudo consultar la actividad.", { recarga++ }) }
            alumnos.isEmpty() -> item { Text("Tus alumnos aún no registran respuestas esta semana.") }
            else -> items(alumnos, key = { it.id }) { alumno ->
                Tarjeta {
                    Text(alumno.nombre, style = MaterialTheme.typography.titleMedium)
                    Text("${alumno.intentos} respuestas · ${alumno.aciertos} aciertos")
                }
            }
        }
    }
}

private fun lunesAnterior(): String {
    val lima = TimeZone.getTimeZone("America/Lima")
    val fecha = Calendar.getInstance(lima)
    val diasDesdeLunes = (fecha.get(Calendar.DAY_OF_WEEK) + 5) % 7
    fecha.add(Calendar.DAY_OF_MONTH, -7 - diasDesdeLunes)
    return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = lima }.format(fecha.time)
}
