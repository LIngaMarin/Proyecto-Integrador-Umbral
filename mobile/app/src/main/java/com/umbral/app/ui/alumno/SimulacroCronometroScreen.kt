package com.umbral.app.ui.alumno

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.ui.common.AvisoDemo
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.Etiqueta
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TarjetaDato
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.theme.Acento
import com.umbral.app.ui.theme.AcentoOscuro
import com.umbral.app.ui.theme.ErrorRojo
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Primario
import com.umbral.app.ui.theme.Tinta

/** HU 49: simulacro con tiempo límite, corrección automática y puntaje sobre 20. */
@Composable
fun SimulacroCronometroScreen(onVolver: () -> Unit, modifier: Modifier = Modifier) {
    val vm: SimulacroCronometroViewModel = viewModel(factory = SimulacroCronometroViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().background(Fondo)) {
        if (!estado.enCurso) TextButton(onClick = onVolver, modifier = Modifier.padding(horizontal = 8.dp)) { Text("← Volver") }
        Encabezado(
            "Simulacro",
            when {
                estado.enCurso -> "Tiempo restante ${estado.reloj}"
                estado.resultado != null -> "Resultado"
                else -> "Practica con tiempo, como el examen real"
            },
        )
        if (vm.esDemo) AvisoDemo(modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp))
        estado.error?.let { Text(it, color = ErrorRojo, modifier = Modifier.padding(16.dp)) }
        val sim = estado.simulacro
        val res = estado.resultado
        when {
            res != null -> Resultado(estado, onOtro = vm::reiniciar)
            sim != null -> EnCurso(estado, vm)
            else -> Configurar(estado, vm)
        }
    }
}

@Composable
private fun Configurar(estado: SimulacroUiState, vm: SimulacroCronometroViewModel) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloSeccion("Preguntas")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 20).forEach { n ->
                FilterChip(selected = estado.cantidad == n, onClick = { vm.elegirCantidad(n) }, label = { Text("$n") })
            }
        }
        TituloSeccion("Tiempo")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 20, 40).forEach { n ->
                FilterChip(selected = estado.minutos == n, onClick = { vm.elegirMinutos(n) }, label = { Text("$n min") })
            }
        }
        Text("Al acabarse el tiempo se entrega solo. Las preguntas salen del banco aprobado por tus docentes.",
            style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = vm::empezar, enabled = !estado.cargando, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Primario),
        ) { Text(if (estado.cargando) "Armando…" else "Empezar") }
    }
}

@Composable
private fun EnCurso(estado: SimulacroUiState, vm: SimulacroCronometroViewModel) {
    val sim = estado.simulacro ?: return
    val p = sim.preguntas[estado.actual]
    val urgente = estado.segundosRestantes <= 60
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Pregunta ${estado.actual + 1} de ${sim.preguntas.size}", fontWeight = FontWeight.SemiBold)
            Etiqueta("⏱ ${estado.reloj}", if (urgente) Primario else Tinta)
        }
        LinearProgressIndicator(
            progress = { estado.segundosRestantes / sim.limiteSegundos.toFloat() },
            modifier = Modifier.fillMaxWidth(),
            color = if (urgente) Primario else Acento,
        )
        Tarjeta {
            Etiqueta(p.tema, Luz, Tinta)
            Text(p.enunciado, style = MaterialTheme.typography.titleMedium)
            p.opciones.forEach { op ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.responder(p.id, op) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = estado.respuestas[p.id] == op, onClick = { vm.responder(p.id, op) })
                    Text(op)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.irA(estado.actual - 1) }, enabled = estado.actual > 0) { Text("Anterior") }
            if (estado.actual < sim.preguntas.size - 1) {
                Button(onClick = { vm.irA(estado.actual + 1) }) { Text("Siguiente") }
            } else {
                Button(
                    onClick = vm::entregar, enabled = !estado.cargando,
                    colors = ButtonDefaults.buttonColors(containerColor = Primario),
                ) { Text(if (estado.cargando) "Entregando…" else "Entregar") }
            }
        }
        Text("Respondidas: ${estado.respuestas.size} de ${sim.preguntas.size}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Resultado(estado: SimulacroUiState, onOtro: () -> Unit) {
    val r = estado.resultado ?: return
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TarjetaDato("%.1f".format(r.puntaje), "Puntaje / 20", Modifier.weight(1f),
                    color = if (r.puntaje >= 11) AcentoOscuro else Primario)
                TarjetaDato("${r.correctas}/${r.total}", "Correctas", Modifier.weight(1f), color = Tinta)
            }
        }
        if (r.fueraDeTiempo) item { Etiqueta("Entregado fuera de tiempo", Primario) }
        item { Text("Tus respuestas ya cuentan para tus temas débiles.", style = MaterialTheme.typography.bodySmall) }
        items(r.detalle) { d ->
            Tarjeta {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(d.tema, fontWeight = FontWeight.SemiBold)
                    Etiqueta(if (d.acierto) "Correcta" else "Incorrecta", if (d.acierto) AcentoOscuro else ErrorRojo, Color.White)
                }
                Text("Tu respuesta: ${d.respuesta ?: "sin responder"}", style = MaterialTheme.typography.bodySmall)
                if (!d.acierto) Text("Correcta: ${d.correcta}", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Button(onClick = onOtro, modifier = Modifier.fillMaxWidth().background(Color.Transparent, RoundedCornerShape(12.dp))) {
                Text("Otro simulacro")
            }
        }
    }
}
