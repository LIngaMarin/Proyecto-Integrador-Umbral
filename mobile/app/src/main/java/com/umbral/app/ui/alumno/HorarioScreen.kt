package com.umbral.app.ui.alumno

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.domain.Clase
import com.umbral.app.domain.nombreDia
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.EstadoVacio
import kotlinx.coroutines.launch
import java.util.Locale

private val margen = Modifier.padding(horizontal = 16.dp)
private val fondosCurso = listOf(
    Color(0xFFDCE8FF), Color(0xFFDAF2E9), Color(0xFFFFF0CA), Color(0xFFFAE3DF), Color(0xFFEBE4F8),
    Color(0xFFDFF0F7), Color(0xFFE9EFCF), Color(0xFFF8E3F1), Color(0xFFEFE6D8), Color(0xFFE3E8F4),
)
private val tinta = Color(0xFF101B3B)
private val paso = 34.dp
private const val minutosPorFila = 40

private fun minutos(hora: String): Int = hora.substringBefore(':').toInt() * 60 +
    hora.substringAfter(':').take(2).toInt()

private data class Bloque(val clase: Clase, val carril: Int, val carriles: Int = 1)

private fun distribuir(clases: List<Clase>): List<Bloque> {
    val resultado = mutableListOf<Bloque>()
    val grupo = mutableListOf<Bloque>()
    val carriles = mutableListOf<Int>()

    fun cerrarGrupo() {
        resultado.addAll(grupo.map { it.copy(carriles = carriles.size) })
        grupo.clear()
        carriles.clear()
    }

    for (clase in clases.sortedWith(compareBy<Clase> { it.horaInicio }.thenByDescending { it.horaFin })) {
        val inicio = minutos(clase.horaInicio)
        if (carriles.all { it <= inicio }) cerrarGrupo()
        val carrilDisponible = carriles.indexOfFirst { it <= inicio }
        val carril = if (carrilDisponible < 0) carriles.size else carrilDisponible
        if (carril == carriles.size) carriles.add(minutos(clase.horaFin))
        else carriles[carril] = minutos(clase.horaFin)
        grupo.add(Bloque(clase, carril))
    }
    cerrarGrupo()
    return resultado
}

@Composable
fun HorarioScreen() {
    val vm: HorarioViewModel = viewModel(factory = HorarioViewModel.Factory)
    val estado by vm.state.collectAsStateWithLifecycle()
    HorarioContenido(estado.dias.flatMap { it.clases }, estado.cargando, estado.error, vm::cargar)
}

@Composable
fun HorarioContenido(
    clases: List<Clase>, cargando: Boolean, error: String?, reintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var seleccion by remember(clases) { mutableStateOf<Clase?>(null) }
    seleccion?.let { clase ->
        AlertDialog(
            onDismissRequest = { seleccion = null },
            title = { Text(clase.curso) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${nombreDia(clase.dia)} · ${clase.horaInicio} – ${clase.horaFin}")
                    Text("Profesor: ${clase.docente}")
                    Text("Sección: ${clase.seccion}")
                    Text("Aula: ${clase.aula}")
                    Text("Sede: ${clase.sede}")
                }
            },
            confirmButton = { TextButton(onClick = { seleccion = null }) { Text("Cerrar") } },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Encabezado("Horario", "Desliza para ver de lunes a domingo") }
        when {
            error != null -> item { ErrorConReintento(error, reintentar, margen) }
            cargando -> item { CircularProgressIndicator(modifier = margen) }
            else -> {
                item { TextButton(onClick = reintentar, modifier = margen) { Text("Actualizar horario") } }
                if (clases.isEmpty()) item {
                    EstadoVacio("Sin clases programadas", "El horario aparecerá al registrarse las clases.", margen)
                }
                else item { CuadriculaSemanal(clases, onSeleccionar = { seleccion = it }) }
            }
        }
    }
}

@Composable
private fun CuadriculaSemanal(clases: List<Clase>, onSeleccionar: (Clase) -> Unit) {
    val primera = minOf(480, clases.minOf { minutos(it.horaInicio) })
    val ultima = maxOf(1360, clases.maxOf { minutos(it.horaFin) })
    val desde = primera / minutosPorFila * minutosPorFila
    val filas = (ultima - desde + minutosPorFila - 1) / minutosPorFila
    val cursos = remember(clases) { clases.map { it.curso }.distinct().sorted() }
    val bloques = remember(clases) { clases.groupBy { it.dia }.mapValues { distribuir(it.value) } }

    val desplazamiento = rememberScrollState()
    val alcance = rememberCoroutineScope()
    val densidad = LocalDensity.current
    var diaElegido by remember(clases) { mutableStateOf(1) }
    Column(margen.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (dia in 1..7) {
            FilterChip(selected = diaElegido == dia, onClick = {
                diaElegido = dia
                val destino = with(densidad) { (109.dp * (dia - 1)).roundToPx() }
                alcance.launch { desplazamiento.animateScrollTo(destino.coerceAtMost(desplazamiento.maxValue)) }
            }, label = { Text(nombreDia(dia)) })
        }
      }
      Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clipToBounds()) {
        Column(Modifier.width(50.dp)) {
            CabeceraHorario("Hora")
            repeat(filas) { fila ->
                val minuto = desde + fila * minutosPorFila
                CajaHora(String.format(Locale.US, "%02d:%02d", minuto / 60, minuto % 60))
            }
        }
        Row(Modifier.horizontalScroll(desplazamiento), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (dia in 1..7) {
                Column(Modifier.width(108.dp)) {
                    CabeceraHorario(nombreDia(dia), diaElegido == dia)
                    Box(Modifier.fillMaxWidth().height(paso * filas)) {
                        Column(Modifier.fillMaxWidth()) { repeat(filas) { CajaHora("") } }
                        for (bloque in bloques[dia].orEmpty()) {
                            val clase = bloque.clase
                            val ancho = 108.dp / bloque.carriles
                            BloqueHorario(bloque, desde, ancho, fondosCurso[cursos.indexOf(clase.curso) % fondosCurso.size]) {
                                onSeleccionar(clase)
                            }
                        }
                    }
                }
            }
        }
      }
    }
}

@Composable
private fun CabeceraHorario(texto: String, destacado: Boolean = false) {
    val fondo = if (destacado) Color(0xFFFFE4A0) else tinta
    Box(Modifier.fillMaxWidth().height(36.dp).background(fondo), contentAlignment = Alignment.Center) {
        Text(texto, color = if (destacado) tinta else Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun CajaHora(texto: String) {
    Box(Modifier.fillMaxWidth().height(paso).background(MaterialTheme.colorScheme.outlineVariant).padding(bottom = 1.dp)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(start = 4.dp, top = 3.dp)) {
            if (texto.isNotEmpty()) Text(texto, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun BloqueHorario(bloque: Bloque, desde: Int, ancho: Dp, color: Color, onClick: () -> Unit) {
    val clase = bloque.clase
    val inicio = minutos(clase.horaInicio)
    val duracion = minutos(clase.horaFin) - inicio
    val horario = "${clase.horaInicio} – ${clase.horaFin}"
    val superficie = MaterialTheme.colorScheme.surface
    val oscuro = superficie.luminance() < .3f
    Surface(
        onClick = onClick,
        modifier = Modifier.offset(x = ancho * bloque.carril + 2.dp, y = paso * ((inicio - desde).toFloat() / minutosPorFila))
            .width(ancho - 4.dp).height(paso * (duracion.toFloat() / minutosPorFila))
            .semantics { contentDescription = "${clase.curso}, ${nombreDia(clase.dia)}, $horario" },
        shape = MaterialTheme.shapes.small,
        color = if (oscuro) lerp(superficie, color, .25f) else color,
        contentColor = if (oscuro) MaterialTheme.colorScheme.onSurface else tinta,
    ) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
            Text(horario, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(clase.curso, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
