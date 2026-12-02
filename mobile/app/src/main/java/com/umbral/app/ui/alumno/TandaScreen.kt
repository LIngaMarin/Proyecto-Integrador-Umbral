package com.umbral.app.ui.alumno

import com.umbral.app.ui.theme.Tinta
import com.umbral.app.ui.theme.Luz
import androidx.compose.material3.Surface
import java.util.Locale
import kotlinx.coroutines.delay
import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.common.Encabezado
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    var cursoId by remember { mutableStateOf<Long?>(cursoInicial) }
    var nivel by remember { mutableStateOf(niveles.first()) }
    var respuesta by remember(pregunta?.id) { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Fondo).verticalScroll(rememberScrollState())) {
    Encabezado("Práctica", "Resuelve preguntas y revisa el solucionario")
    Column(
        Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (estado.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        when {
            tanda == null -> {
                val curso = estado.cursos.find { it.id == cursoId }
                Selector(curso?.nombre ?: "Selecciona un curso", estado.cursos.map { it.nombre },
                    !estado.cargando) { cursoId = estado.cursos[it].id }
                Selector(nivel.second, niveles.map { it.second }, !estado.cargando) { nivel = niveles[it] }
                Button(
                    onClick = { curso?.let { enExamen = true; vm.iniciar(it.id, nivel.first) } },
                    enabled = curso != null && !estado.cargando,
                ) { Text("Iniciar práctica") }
                if (estado.error != null && estado.cursos.isEmpty()) {
                    OutlinedButton(onClick = vm::cargar, enabled = !estado.cargando) { Text("Reintentar") }
                }
            }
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
                Card(colors = CardDefaults.cardColors(containerColor = Tinta, contentColor = Color.White)) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Práctica de admisión", style = MaterialTheme.typography.labelLarge, color = Luz)
                            Text(tanda.curso, style = MaterialTheme.typography.titleLarge)
                            Text("Pregunta ${tanda.respondidas + 1} de 10")
                        }
                        Cronometro(tanda.id)
                    }
                }
                val bloques = pregunta.enunciado.split("\n\n")
                if (bloques.size > 1) {
                    Text(bloques.first(), style = MaterialTheme.typography.labelLarge)
                    if (bloques.size > 2) Card(Modifier.fillMaxWidth()) {
                        Text(bloques.drop(1).dropLast(1).joinToString("\n\n"), Modifier.padding(16.dp))
                    }
                }
                Text(bloques.last(), style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(
                    progress = { tanda.respondidas / 10f },
                    modifier = Modifier.fillMaxWidth(),
                )
                pregunta.opciones.forEachIndexed { indice, opcion ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = respuesta == opcion,
                            onClick = { respuesta = opcion },
                            enabled = !estado.cargando,
                        )
                        Text("${'A' + indice}. $opcion")
                    }
                }
                Button(
                    onClick = { respuesta?.let(vm::responder) },
                    enabled = respuesta != null && !estado.cargando,
                ) { Text(if (tanda.respondidas == 9) "Terminar práctica" else "Guardar y avanzar") }
                OutlinedButton(onClick = { enExamen = false }, enabled = !estado.cargando) { Text("Pausar práctica") }
            }
            else -> {
                Text("Resultados de la práctica", style = MaterialTheme.typography.titleLarge)
                Text("${tanda.correctas} de 10 correctas")
                tanda.revision.ifEmpty { tanda.errores }.forEach { item ->
                    val fondo = if (item.correcta) Color(0xFFEFFAF3) else Color(0xFFFFF3F4)
                    val texto = if (item.correcta) Color(0xFF16603C) else Color(0xFF942D38)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = fondo, contentColor = texto),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (item.correcta) "✓ Correcta" else "✕ Incorrecta")
                            Text(item.enunciado, style = MaterialTheme.typography.titleMedium)
                            Text("Tu respuesta: ${item.respuesta}")
                            OutlinedButton(
                                onClick = { vm.solucion(item.preguntaId) },
                                enabled = !estado.cargando,
                            ) { Text("Ver solucionario") }
                            estado.soluciones[item.preguntaId]?.let { SolucionCaja(it, "✓ Respuesta correcta y solución") }
                            Button(
                                onClick = { vm.explicar(item.preguntaId) },
                                enabled = !estado.cargando,
                            ) { Text("Explícame con IA") }
                            estado.explicaciones[item.preguntaId]?.let { SolucionCaja(it, "✨ Explicación con IA") }
                        }
                    }
                }
                Button(onClick = vm::cargar, enabled = !estado.cargando) { Text("Iniciar otra práctica") }
            }
        }
    }
    }
}

@Composable
private fun Selector(etiqueta: String, opciones: List<String>, habilitado: Boolean, seleccionar: (Int) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        OutlinedButton(onClick = { abierto = true }, enabled = habilitado && opciones.isNotEmpty()) {
            Text(etiqueta)
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEachIndexed { i, opcion ->
                DropdownMenuItem(text = { Text(opcion) }, onClick = { abierto = false; seleccionar(i) })
            }
        }
    }
}

/** Tiempo sugerido de la práctica: 20 minutos que bajan hasta cero. No bloquea la práctica. */
@Composable
private fun Cronometro(id: Long) {
    // Se guarda el tiempo que queda: al pausar el reloj se congela y al volver sigue desde ahí.
    val contexto = LocalContext.current
    val prefs = remember { contexto.getSharedPreferences("reloj_practica", Context.MODE_PRIVATE) }
    var restanteMs by remember(id) { mutableStateOf(prefs.getLong("restante_$id", 1_200_000L)) }
    LaunchedEffect(id) {
        var ultimo = SystemClock.elapsedRealtime()
        while (restanteMs > 0) {
            delay(250)
            val ahora = SystemClock.elapsedRealtime()
            restanteMs = (restanteMs - (ahora - ultimo)).coerceAtLeast(0L)
            ultimo = ahora
            prefs.edit().putLong("restante_$id", restanteMs).apply()
        }
    }
    val segundos = (restanteMs + 999) / 1000
    Surface(color = Color(0xFF263957), contentColor = Color.White, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("Tiempo sugerido", style = MaterialTheme.typography.labelSmall)
            Text(
                String.format(Locale.ROOT, "%02d:%02d", segundos / 60, segundos % 60),
                color = Luz,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

/** Caja clara para la solución: se distingue del rojo de la respuesta incorrecta. */
@Composable
private fun SolucionCaja(texto: String, titulo: String) {
    Surface(
        color = Color.White,
        contentColor = Tinta,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, Color(0xFFD9DEEA)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(titulo, color = Color(0xFF16603C), fontWeight = FontWeight.Bold)
            Text(texto)
        }
    }
}
