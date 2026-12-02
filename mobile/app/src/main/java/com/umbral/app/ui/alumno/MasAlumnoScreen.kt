package com.umbral.app.ui.alumno

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.theme.TextoSuave

/** Pestaña "Más" del alumno: asistencia por QR, simulacro con cronómetro, dudas y agenda. */
@Composable
fun MasAlumnoScreen(
    onAsistencia: () -> Unit,
    onSimulacro: () -> Unit,
    onDudas: () -> Unit,
    onAgenda: (() -> Unit)?,
    onCursos: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(Fondo).verticalScroll(rememberScrollState())) {
        Encabezado("Más", "Herramientas para tu preparación")
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            onCursos?.let { Opcion("📚", "Cursos", "Tus cursos y sus prácticas", it) }
            Opcion("📲", "Marcar asistencia", "Escanea el QR de tu clase", onAsistencia)
            Opcion("⏱", "Simulacro con cronómetro", "Practica con tiempo y recibe tu nota", onSimulacro)
            Opcion("💬", "Mis dudas", "Envía una duda con foto y mira la respuesta", onDudas)
            onAgenda?.let { Opcion("📅", "Agenda", "Simulacros programados y asistencia", it) }
        }
    }
}

@Composable
private fun Opcion(icono: String, titulo: String, detalle: String, onClick: () -> Unit) {
    Tarjeta(modifier = Modifier.clickable(onClick = onClick)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icono, style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.fillMaxWidth()) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(detalle, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            }
        }
    }
}
