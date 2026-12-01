package com.umbral.app.ui.alumno

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.umbral.app.R
import com.umbral.app.UmbralApplication
import com.umbral.app.data.remote.CursoTandaDto
import com.umbral.app.data.remote.UmbralApi
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.common.ImagenCampus
import kotlinx.coroutines.CancellationException

private val fotosCursos = listOf(R.drawable.inicio_estudio, R.drawable.curso_aula, R.drawable.curso_estudiantes)
private val tintasCursos = listOf(Color(0xFF254A7C), Color(0xFF1C675C), Color(0xFF75532A),
    Color(0xFF863E40), Color(0xFF5C427F), Color(0xFF265774), Color(0xFF546937),
    Color(0xFF793D66), Color(0xFF694C2E), Color(0xFF4B5892))

@Composable
fun CursosAlumnoScreen(
    volver: () -> Unit,
    api: UmbralApi = (LocalContext.current.applicationContext as UmbralApplication).container.api,
    practicar: (Long) -> Unit,
) {
    var cursos by remember { mutableStateOf<List<CursoTandaDto>?>(null) }
    var error by remember { mutableStateOf(false) }
    var intento by remember { mutableIntStateOf(0) }
    var abierto by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(api, intento) {
        error = false
        try {
            cursos = api.cursosPractica()
        } catch (excepcion: CancellationException) {
            throw excepcion
        } catch (_: Exception) {
            error = true
        }
    }
    LazyColumn(Modifier.fillMaxSize().testTag("catalogo-cursos"), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column {
                TextButton(onClick = volver) { Text("Volver a inicio") }
                Text("Cursos", style = MaterialTheme.typography.headlineMedium)
                Text("Tus cursos matriculados y sus prácticas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val disponibles = cursos
        when {
            error -> item { ErrorConReintento("No se pudieron cargar tus cursos.", onReintentar = { intento++ }) }
            disponibles == null -> item { CircularProgressIndicator() }
            disponibles.isEmpty() -> item { EstadoVacio("Sin cursos", "Aquí aparecerán tus matrículas activas.") }
            else -> itemsIndexed(disponibles, key = { _, curso -> curso.id }) { i, curso ->
                Card(modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                    ImagenCampus(Modifier.fillMaxWidth().height(108.dp), fotosCursos[i % fotosCursos.size], tintasCursos[i % tintasCursos.size])
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { abierto = if (abierto == curso.id) null else curso.id }) {
                            Text(curso.nombre, style = MaterialTheme.typography.titleLarge)
                        }
                        if (abierto == curso.id) {
                            for (seccion in curso.secciones) {
                                Text("Sección ${seccion.nombre}", style = MaterialTheme.typography.titleSmall)
                                Text(seccion.docentes.joinToString().ifBlank { "Docente por asignar" },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { practicar(curso.id) }) { Text("Ir a practicar  →") }
                        }
                    }
                }
            }
        }
    }
}
