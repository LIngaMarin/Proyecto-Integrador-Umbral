package com.umbral.app.ui.alumno

import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.common.Encabezado
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.umbral.app.data.remote.AsistenciaAlumnoDto
import com.umbral.app.data.remote.SimulacroAlumnoDto
import com.umbral.app.data.remote.UmbralApi
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.common.contenedor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

private val zonaLima = TimeZone.getTimeZone("America/Lima")
private fun formatoFecha(patron: String) = SimpleDateFormat(patron, Locale.forLanguageTag("es-PE")).apply {
    timeZone = zonaLima
}

private fun fechaLegible(fecha: String): String =
    formatoFecha("yyyy-MM-dd").parse(fecha)?.let { formatoFecha("d 'de' MMMM").format(it) } ?: fecha

data class AgendaAlumnoUi(
    val cargando: Boolean = true,
    val simulacros: List<SimulacroAlumnoDto> = emptyList(),
    val asistencias: List<AsistenciaAlumnoDto> = emptyList(),
    val error: String? = null,
)

class AgendaAlumnoViewModel(private val api: UmbralApi, private val cerrarSesion: suspend () -> Unit) : ViewModel() {
    private val _estado = MutableStateFlow(AgendaAlumnoUi())
    val estado = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        viewModelScope.launch {
            _estado.value = AgendaAlumnoUi()
            try {
                val limite = Calendar.getInstance(zonaLima).apply { add(Calendar.DAY_OF_MONTH, 30) }
                val hasta = formatoFecha("yyyy-MM-dd").format(limite.time)
                _estado.value = AgendaAlumnoUi(false, api.simulacrosAlumno(hasta), api.asistenciaAlumno())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is HttpException && error.code() == 401) cerrarSesion()
                _estado.value = AgendaAlumnoUi(cargando = false, error = "No se pudo cargar tu agenda.")
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = contenedor()
                AgendaAlumnoViewModel(app.api, app::cerrarSesion)
            }
        }
    }
}

@Composable
fun AgendaAlumnoScreen() {
    val vm: AgendaAlumnoViewModel = viewModel(factory = AgendaAlumnoViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()
    val error = estado.error
    Column(Modifier.fillMaxSize().background(Fondo)) {
    Encabezado("Agenda", "Simulacros y asistencia de los últimos 30 días")
    LazyColumn(
        Modifier.weight(1f),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            estado.cargando -> item { CircularProgressIndicator() }
            error != null -> item { ErrorConReintento(error, onReintentar = vm::cargar) }
            else -> {
                item { TituloSeccion("Próximos simulacros") }
                if (estado.simulacros.isEmpty()) item { Text("No hay simulacros programados.") }
                items(estado.simulacros, key = { "simulacro-${it.id}" }) { evento ->
                    Tarjeta {
                        Text(fechaLegible(evento.fecha))
                        Text(evento.nombre)
                    }
                }
                item { TituloSeccion("Asistencia de los últimos 30 días") }
                if (estado.asistencias.isEmpty()) item { Text("Aún no tienes asistencia registrada.") }
                items(estado.asistencias, key = { "asistencia-${it.fecha}" }) { asistencia ->
                    Tarjeta {
                        Text(fechaLegible(asistencia.fecha))
                        Text(asistencia.estado)
                    }
                }
            }
        }
    }
    }
}
