package com.umbral.app.ui.apoderado

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.umbral.app.ui.common.ErrorConReintento
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.domain.EstadoAsistencia
import com.umbral.app.domain.Hijo
import com.umbral.app.domain.RegistroAsistencia
import com.umbral.app.domain.ResultadoSimulacro
import com.umbral.app.R
import com.umbral.app.UmbralApplication
import com.umbral.app.data.remote.AsistenciaClaseDto
import com.umbral.app.data.remote.CursoTandaDto
import com.umbral.app.ui.common.AsistenciaPorCurso
import com.umbral.app.ui.common.ImagenCampus
import com.umbral.app.ui.common.Etiqueta
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TarjetaDato
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.theme.AcentoOscuro
import com.umbral.app.ui.theme.ErrorRojo
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Primario
import com.umbral.app.ui.theme.Tinta
import kotlinx.coroutines.CancellationException

@Composable
fun MisHijosScreen(
    nombre: String,
    hijos: List<Hijo>,
    hijoId: Int,
    onElegirHijo: (Int) -> Unit,
    onSalir: () -> Unit,
    modifier: Modifier = Modifier,
    onCuenta: (() -> Unit)? = null,
) {
    val vm: MisHijosViewModel = viewModel(factory = MisHijosViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()

    LaunchedEffect(hijoId) {
        if (hijoId >= 0) vm.cargar(hijoId)
    }

    val hijo = hijos.firstOrNull { it.id == hijoId }
    val listo = !estado.cargando && estado.hijoId == hijoId

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            onCuenta?.let { TextButton(onClick = it) { Text("Mi cuenta") } }
            TextButton(onClick = onSalir) { Text("Salir") }
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
            ImagenCampus(Modifier.matchParentSize(), R.drawable.curso_estudiantes)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hola, $nombre", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Text("Asistencia y progreso de tus hijos", color = Color.White)
            }
        }
        SelectorHijos(
            hijos = hijos,
            hijoId = hijoId,
            onElegir = onElegirHijo,
            modifier = Modifier.padding(vertical = 12.dp),
        )

        if (hijos.isEmpty()) {
            EstadoVacio("Sin hijos vinculados", "Pide a la institución que vincule a tu hijo con tu cuenta.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "asistencia-por-clase") { AsistenciaHijo(hijoId) }
                if (estado.error != null) {
                    item { ErrorConReintento(estado.error.orEmpty(), onReintentar = { vm.cargar(hijoId, forzar = true) }) }
                } else if (!listo) {
                    item { Text("Cargando…") }
                } else {
                    item { TituloSeccion("Asistencia de ${hijo?.nombre ?: "tu hijo"}") }
                    item {
                        TarjetaDato(
                            valor = "${estado.porcentaje}%",
                            etiqueta = "de asistencia (presentes + tardanzas)",
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TarjetaDato(
                                valor = "${estado.presentes}",
                                etiqueta = "Presentes",
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            TarjetaDato(
                                valor = "${estado.tardanzas}",
                                etiqueta = "Tardanzas",
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            TarjetaDato(
                                valor = "${estado.faltas}",
                                etiqueta = "Faltas",
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    if (estado.asistencia.isEmpty()) {
                        item { EstadoVacio("Sin registros", "Aún no hay asistencia registrada.") }
                    }
                    items(estado.asistencia) { r -> RegistroCard(r) }

                    item { TituloSeccion("Simulacros") }
                    item {
                        Tarjeta {
                            Text(
                                "Tendencia: ${estado.tendencia.texto}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (estado.resultados.isEmpty()) {
                        item { EstadoVacio("Sin simulacros rendidos", "Aquí aparecerán sus puntajes.") }
                    }
                    items(estado.resultados) { r -> ResultadoCard(r) }
                }
            }
        }
    }
}

@Composable
private fun AsistenciaHijo(hijoId: Int) {
    if (hijoId < 0) return
    val api = (LocalContext.current.applicationContext as UmbralApplication).container.api
    var registros by remember(hijoId) { mutableStateOf<List<AsistenciaClaseDto>?>(null) }
    var cursos by remember(hijoId) { mutableStateOf<List<CursoTandaDto>>(emptyList()) }
    var error by remember(hijoId) { mutableStateOf(false) }
    var intento by remember(hijoId) { mutableIntStateOf(0) }
    LaunchedEffect(hijoId, intento) {
        error = false
        try {
            cursos = api.cursosHijo(hijoId)
            registros = api.asistenciaClasesHijo(hijoId)
        } catch (excepcion: CancellationException) {
            throw excepcion
        } catch (_: Exception) {
            error = true
        }
    }
    val clases = registros
    when {
        error -> ErrorConReintento("No se pudo consultar la asistencia por clase.", onReintentar = { intento++ })
        clases == null -> Text("Cargando asistencia por clase…")
        else -> AsistenciaPorCurso(cursos, clases)
    }
}

@Composable
private fun RegistroCard(r: RegistroAsistencia) {
    Tarjeta {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(r.fecha, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            EtiquetaEstado(r.estado)
        }
    }
}

@Composable
private fun ResultadoCard(r: ResultadoSimulacro) {
    Tarjeta {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(r.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    r.fecha,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${r.puntaje} pts",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Primario,
            )
        }
    }
}

@Composable
private fun EtiquetaEstado(estado: EstadoAsistencia) {
    when (estado) {
        EstadoAsistencia.PRESENTE -> Etiqueta(estado.texto, AcentoOscuro, Color.White)
        EstadoAsistencia.TARDANZA -> Etiqueta(estado.texto, Luz, Tinta)
        EstadoAsistencia.FALTA -> Etiqueta(estado.texto, ErrorRojo, Color.White)
    }
}
