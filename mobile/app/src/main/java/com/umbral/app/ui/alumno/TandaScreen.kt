package com.umbral.app.ui.alumno

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val niveles = listOf("FACIL" to "Fácil", "INTERMEDIO" to "Intermedio", "DIFICIL" to "Difícil")

@Composable
fun TandaScreen(vm: TandaViewModel) {
    // También actualiza el estado si una práctica se abrió en el Campus mientras
    // el alumno estaba en otra pestaña de Android.
    LaunchedEffect(vm) { vm.cargar() }
    val estado by vm.estado.collectAsStateWithLifecycle()
    val tanda = estado.tanda
    val pregunta = tanda?.pregunta
    var cursoId by remember { mutableStateOf<Long?>(null) }
    var nivel by remember { mutableStateOf(niveles.first()) }
    var respuesta by remember(pregunta?.id) { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Prácticas", style = MaterialTheme.typography.headlineMedium)
        if (estado.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        when {
            tanda == null -> {
                val curso = estado.cursos.find { it.id == cursoId }
                Selector(curso?.nombre ?: "Selecciona un curso", estado.cursos.map { it.nombre },
                    !estado.cargando) { cursoId = estado.cursos[it].id }
                Selector(nivel.second, niveles.map { it.second }, !estado.cargando) { nivel = niveles[it] }
                Button(
                    onClick = { curso?.let { vm.iniciar(it.id, nivel.first) } },
                    enabled = curso != null && !estado.cargando,
                ) { Text("Iniciar práctica") }
                if (estado.error != null && estado.cursos.isEmpty()) {
                    OutlinedButton(onClick = vm::cargar, enabled = !estado.cargando) { Text("Reintentar") }
                }
            }
            pregunta != null -> {
                Text(tanda.curso)
                Text("Pregunta ${tanda.respondidas + 1} de 10")
                Text(pregunta.enunciado, style = MaterialTheme.typography.titleLarge)
                pregunta.opciones.forEach { opcion ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = respuesta == opcion,
                            onClick = { respuesta = opcion },
                            enabled = !estado.cargando,
                        )
                        Text(opcion)
                    }
                }
                Button(
                    onClick = { respuesta?.let(vm::responder) },
                    enabled = respuesta != null && !estado.cargando,
                ) { Text(if (tanda.respondidas == 9) "Terminar práctica" else "Guardar y avanzar") }
            }
            else -> {
                Text("Resultados de la práctica", style = MaterialTheme.typography.titleLarge)
                Text("${tanda.correctas} de 10 correctas")
                tanda.errores.forEach { error ->
                    Text(error.enunciado, style = MaterialTheme.typography.titleMedium)
                    Text("Tu respuesta: ${error.respuesta}")
                    OutlinedButton(
                        onClick = { vm.solucion(error.preguntaId) },
                        enabled = !estado.cargando,
                    ) { Text("Ver solucionario") }
                    estado.soluciones[error.preguntaId]?.let { Text(it) }
                }
                Button(onClick = vm::cargar, enabled = !estado.cargando) { Text("Iniciar otra práctica") }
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
