package com.umbral.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.umbral.app.data.remote.AsistenciaClaseDto
import kotlin.math.roundToInt

@Composable
fun AsistenciaPorCurso(registros: List<AsistenciaClaseDto>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloSeccion("Asistencia por clase")
        if (registros.isEmpty()) Text("No hay clases cerradas en los últimos 30 días.")
        for ((curso, clases) in registros.groupBy { it.curso }) {
            val presentes = clases.count { it.presente }
            val avance = presentes.toFloat() / clases.size
            val porcentaje = (avance * 100).roundToInt()
            Tarjeta {
                Text(curso, style = MaterialTheme.typography.titleMedium)
                Text("$porcentaje% asistencia · ${100 - porcentaje}% inasistencia")
                LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF269574), trackColor = Color(0xFFC15A55))
                for (clase in clases) {
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(clase.titulo, style = MaterialTheme.typography.titleSmall)
                            Text(clase.fecha.replace('T', ' ').take(16), style = MaterialTheme.typography.labelMedium)
                        }
                        Text(if (clase.presente) "Presente" else "Ausente",
                            color = if (clase.presente) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
