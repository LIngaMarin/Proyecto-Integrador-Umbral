package com.umbral.app.ui.alumno

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.umbral.app.ui.common.ErrorConReintento
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.domain.Clase
import com.umbral.app.domain.nombreDia
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.common.TituloSeccion

private val margenH = Modifier.padding(horizontal = 16.dp)
private val fondosCurso = listOf(
    Color(0xFFE6ECFF), Color(0xFFDFF6EF), Color(0xFFFFF0CA), Color(0xFFFAE7E4), Color(0xFFEEE6FB),
)
private val tintaHorario = Color(0xFF101B3B)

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
    var seleccion by remember(clases) { mutableStateOf<Clase?>(null) }
    val clasesDelDia = clases.filter { it.dia == dia }.sortedBy { it.horaInicio }
    val cursos = remember(clases) { clases.map { it.curso }.distinct().sorted() }
    seleccion?.let { clase ->
        AlertDialog(
            onDismissRequest = { seleccion = null },
            title = { Text(clase.curso) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${nombreDia(clase.dia)} · ${clase.horaInicio} – ${clase.horaFin}")
                    Text("Docente: ${clase.docente}")
                    Text("Sección: ${clase.seccion}")
                    Text(listOf(clase.aula, clase.sede).filter { it.isNotBlank() }.joinToString(" · "))
                }
            },
            confirmButton = { TextButton(onClick = { seleccion = null }) { Text("Cerrar") } },
        )
    }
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
            item {
                Row(
                    modifier = margenH.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TituloSeccion(nombreDia(dia))
                    TextButton(onClick = reintentar) { Text("Actualizar horario") }
                }
            }
            items(clasesDelDia, key = { it.id }) { clase ->
                Row(margenH.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(clase.horaInicio, modifier = Modifier.width(46.dp).padding(top = 12.dp),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Surface(
                        onClick = { seleccion = clase },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        color = fondosCurso[cursos.indexOf(clase.curso) % fondosCurso.size],
                        contentColor = tintaHorario,
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(clase.curso, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Hasta las ${clase.horaFin} · Sección ${clase.seccion}",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
