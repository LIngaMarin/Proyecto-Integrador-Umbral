package com.umbral.app.ui.alumno

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.umbral.app.ui.common.ErrorConReintento
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.domain.Clase
import com.umbral.app.domain.nombreDia
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.theme.AcentoOscuro

private val margenH = Modifier.padding(horizontal = 16.dp)

@Composable
fun HorarioScreen() {
    val vm: HorarioViewModel = viewModel(factory = HorarioViewModel.Factory)
    val estado by vm.state.collectAsStateWithLifecycle()

    HorarioContenido(estado.dias.flatMap { it.clases }, estado.cargando, estado.error, vm::cargar)
}

@Composable
fun HorarioContenido(clases: List<Clase>, cargando: Boolean, error: String?, reintentar: () -> Unit,
                     modifier: Modifier = Modifier) {
    var dia by remember(clases) { mutableIntStateOf(clases.firstOrNull()?.dia ?: 1) }
    val clasesDelDia = clases.filter { it.dia == dia }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Encabezado(titulo = "Horario", subtitulo = "Tus clases de la semana") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items((1..7).toList()) { opcion ->
                    FilterChip(selected = opcion == dia, onClick = { dia = opcion }, label = { Text(nombreDia(opcion)) })
                }
            }
        }
        val errorCarga = error
        if (errorCarga != null) {
            item { ErrorConReintento(errorCarga, onReintentar = reintentar, modifier = margenH) }
        }

        if (cargando) {
            item { CircularProgressIndicator(modifier = margenH) }
        }

        if (!cargando && error == null && clasesDelDia.isEmpty()) {
            item {
                EstadoVacio(
                    titulo = "Sin clases programadas",
                    detalle = "Elige otro día en el calendario.",
                    modifier = margenH,
                )
            }
        }

        if (!cargando && error == null) {
            item { TituloSeccion(nombreDia(dia), modifier = margenH) }
            items(clasesDelDia) { clase ->
                Tarjeta(modifier = margenH) {
                    Text(
                        "${clase.horaInicio} – ${clase.horaFin}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = AcentoOscuro,
                    )
                    Text(clase.curso, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Sección ${clase.seccion} · ${clase.aula} · ${clase.sede}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Docente: ${clase.docente}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
