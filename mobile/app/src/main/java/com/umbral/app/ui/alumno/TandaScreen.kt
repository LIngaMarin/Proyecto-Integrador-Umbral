package com.umbral.app.ui.alumno

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.SystemClock
import com.umbral.app.ui.common.EstadoVacio
import kotlinx.coroutines.delay
import java.util.Locale

private val niveles = listOf("FACIL" to "Fácil", "INTERMEDIO" to "Intermedio", "DIFICIL" to "Difícil")

@Composable
fun TandaScreen(vm: TandaViewModel, cursoInicial: Long? = null) {
    // También actualiza el estado si una práctica se abrió en el Campus mientras
    // el alumno estaba en otra pestaña de Android.
    LaunchedEffect(vm) { vm.cargar() }
    val estado by vm.estado.collectAsStateWithLifecycle()
    val tanda = estado.tanda
    val pregunta = tanda?.pregunta
    var enExamen by remember { mutableStateOf(false) }
    var confirmarCierre by remember { mutableStateOf(false) }
    var nivel by remember { mutableStateOf(niveles.first()) }
    var respuesta by remember(pregunta?.id) { mutableStateOf<String?>(null) }
    val resolver = LocalContext.current.contentResolver
    val guardarPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && tanda != null) vm.guardarPdf(tanda.id, uri, resolver)
    }

    if (tanda == null) {
        CatalogoCursos(
            cursos = estado.cursos,
            titulo = "Prácticas",
            subtitulo = "Abre un curso y elige un nivel para resolver 10 preguntas.",
            etiqueta = "catalogo-practicas",
            cursoInicial = cursoInicial,
            cabecera = {
                if (estado.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!estado.cargando && estado.error == null && estado.cursos.isEmpty()) {
                    EstadoVacio("Sin cursos", "Aquí aparecerán tus cursos matriculados.")
                }
                TextButton(onClick = vm::cargar, enabled = !estado.cargando) {
                    Text(if (estado.error == null) "Actualizar avance" else "Reintentar")
                }
            },
        ) { curso ->
            Selector("Nivel · ${nivel.second}", niveles.map { it.second }, !estado.cargando) {
                nivel = niveles[it]
            }
            Button(
                onClick = { enExamen = true; vm.iniciar(curso.id, nivel.first) },
                enabled = !estado.cargando,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Iniciar práctica") }
        }
        return
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Prácticas", style = MaterialTheme.typography.headlineMedium)
        if (estado.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        estado.mensaje?.let { Text(it) }

        when {
            pregunta != null && !enExamen -> {
                Text("Práctica pendiente", style = MaterialTheme.typography.titleLarge)
                Text("${tanda.curso} · ${tanda.respondidas} de 10 respondidas")
                Button(onClick = { enExamen = true }, enabled = !estado.cargando) { Text("Continuar práctica") }
                OutlinedButton(onClick = { confirmarCierre = true }, enabled = !estado.cargando) {
                    Text("Cerrar esta práctica")
                }
                if (confirmarCierre) AlertDialog(
                    onDismissRequest = { confirmarCierre = false },
                    title = { Text("¿Cerrar esta práctica?") },
                    text = { Text("Las respuestas enviadas seguirán en tu historial.") },
                    confirmButton = { Button(onClick = { confirmarCierre = false; vm.cerrar(tanda.id) }) { Text("Cerrar práctica") } },
                    dismissButton = { OutlinedButton(onClick = { confirmarCierre = false }) { Text("Volver") } },
                )
            }
            pregunta != null -> {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101B3B), contentColor = Color.White)) {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
                        val resumen = @Composable {
                          Column {
                            Text("Práctica de admisión", style = MaterialTheme.typography.labelLarge)
                            Text(tanda.curso, style = MaterialTheme.typography.titleLarge)
                            Text("Pregunta ${tanda.respondidas + 1} de 10")
                          }
                        }
                        if (maxWidth < 300.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                resumen()
                                Cronometro(tanda.id, tanda.segundosTranscurridos)
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.weight(1f)) { resumen() }
                                Cronometro(tanda.id, tanda.segundosTranscurridos)
                            }
                        }
                    }
                }
                val bloques = pregunta.enunciado.split("\n\n")
                val lecturaAnterior = pregunta.tema == "Comunicación" && bloques.size > 1
                Text(if (lecturaAnterior) bloques.first() else pregunta.tema, style = MaterialTheme.typography.labelLarge)
                val lectura = if (lecturaAnterior) bloques.drop(1).dropLast(1) else bloques.dropLast(1)
                if (lectura.isNotEmpty()) {
                    Card(Modifier.fillMaxWidth()) {
                        Text(lectura.joinToString("\n\n"), Modifier.padding(16.dp))
                    }
                }
                Text(bloques.last(), style = MaterialTheme.typography.titleLarge)
                val avance by animateFloatAsState(tanda.respondidas / 10f, label = "Avance de práctica")
                LinearProgressIndicator(
                    progress = { avance },
                    modifier = Modifier.fillMaxWidth(),
                )
                pregunta.opciones.forEachIndexed { indice, opcion ->
                    val elegida = respuesta == opcion
                    Surface(shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, if (elegida) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        color = if (elegida) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (elegida) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) {
                        Row(Modifier.fillMaxWidth().testTag("tanda-opcion-$indice")
                            .selectable(elegida, enabled = !estado.cargando, role = Role.RadioButton, onClick = { respuesta = opcion })
                            .padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RadioButton(selected = elegida, onClick = null)
                            Text("${'A' + indice}. $opcion")
                        }
                    }
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { respuesta?.let(vm::responder) },
                    enabled = respuesta != null && !estado.cargando,
                ) { Text(if (tanda.respondidas == 9) "Terminar práctica" else "Guardar y avanzar") }
                OutlinedButton(onClick = { enExamen = false }, enabled = !estado.cargando) { Text("Pausar práctica") }
                OutlinedButton(onClick = vm::cargar, enabled = !estado.cargando) { Text("Actualizar avance") }
            }
            else -> {
                Text("Resultados de la práctica", style = MaterialTheme.typography.titleLarge)
                val correctas = tanda.correctas ?: 0
                GraficoRonda(correctas, 10)
                Button(onClick = { guardarPdf.launch("umbral-practica-${tanda.id}.pdf") }, enabled = !estado.cargando) {
                    Text("Descargar solucionario PDF")
                }
                Button(onClick = vm::cargar, enabled = !estado.cargando) { Text("Iniciar otra práctica") }
            }
        }
    }
}

@Composable
private fun Cronometro(id: Long, segundosIniciales: Long) {
    val disponibles = 1200L - segundosIniciales.coerceIn(0L, 1200L)
    var segundos by remember(id, segundosIniciales) { mutableStateOf(disponibles) }
    LaunchedEffect(id, segundosIniciales) {
        val inicio = SystemClock.elapsedRealtime()
        while (segundos > 0) {
            delay(1000)
            segundos = (disponibles - (SystemClock.elapsedRealtime() - inicio) / 1000).coerceAtLeast(0L)
        }
    }
    Surface(color = Color(0xFF263957), contentColor = Color.White, shape = MaterialTheme.shapes.medium) {
      Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text("Tiempo sugerido", style = MaterialTheme.typography.labelSmall)
        Text(String.format(Locale.ROOT, "%02d:%02d", segundos / 60, segundos % 60),
            color = Color(0xFFFFDA83), style = MaterialTheme.typography.titleLarge)
      }
    }
}

@Composable
fun GraficoRonda(correctas: Int, total: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(80.dp)) {
                val trazo = Stroke(9.dp.toPx())
                drawArc(Color(0xFFC05645), -90f, 360f, false, style = trazo)
                drawArc(Color(0xFF18765A), -90f, 360f * correctas / total.coerceAtLeast(1), false, style = trazo)
            }
            Text("$correctas/$total", style = MaterialTheme.typography.titleLarge)
        }
        Column {
            Text("Aciertos: $correctas")
            Text("Errores: ${total - correctas}")
        }
    }
}

@Composable
private fun Selector(etiqueta: String, opciones: List<String>, habilitado: Boolean, seleccionar: (Int) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { abierto = true }, enabled = habilitado && opciones.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()) {
            Text(etiqueta)
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEachIndexed { i, opcion ->
                DropdownMenuItem(text = { Text(opcion) }, onClick = { abierto = false; seleccionar(i) })
            }
        }
    }
}
