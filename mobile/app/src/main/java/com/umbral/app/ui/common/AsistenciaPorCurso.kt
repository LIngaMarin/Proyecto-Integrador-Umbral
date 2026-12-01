package com.umbral.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.umbral.app.data.remote.AsistenciaClaseDto
import com.umbral.app.data.remote.CursoTandaDto
import kotlin.math.roundToInt

@Composable
fun AsistenciaPorCurso(cursos: List<CursoTandaDto>, registros: List<AsistenciaClaseDto>) {
    val porCurso = registros.groupBy { it.cursoId }
    val nombres = (cursos.map { it.id to it.nombre } + registros.map { it.cursoId to it.curso }).toMap()
    var expandido by rememberSaveable(nombres.keys.toList()) { mutableStateOf<Long?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloSeccion("Asistencia por clase")
        if (nombres.isEmpty()) Text("Aún no hay cursos con matrícula activa.")
        for ((id, curso) in nombres) {
            val clases = porCurso[id].orEmpty()
            Tarjeta {
                val abierto = expandido == id
                TextButton(onClick = { expandido = if (abierto) null else id }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(curso, style = MaterialTheme.typography.titleMedium)
                        Text(if (abierto) "−" else "+")
                    }
                }
                if (abierto) {
                    if (clases.isEmpty()) {
                        Text("Sin clases cerradas en los últimos 30 días.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val presentes = clases.count { it.presente }
                        val avance = presentes.toFloat() / clases.size
                        val porcentaje = (avance * 100).roundToInt()
                        Text("$porcentaje% asistencia · ${100 - porcentaje}% inasistencia")
                        LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFF269574), trackColor = Color(0xFFC15A55))
                        Text("$presentes presentes · ${clases.size - presentes} ausencias")
                        for (clase in clases) {
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(clase.fecha.substringBefore('T').split('-').reversed().joinToString("/"))
                                Text(if (clase.presente) "Presente" else "Ausente",
                                    color = if (clase.presente) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
