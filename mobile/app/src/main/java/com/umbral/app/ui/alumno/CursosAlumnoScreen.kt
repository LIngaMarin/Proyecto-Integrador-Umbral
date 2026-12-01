package com.umbral.app.ui.alumno

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbral.app.R
import com.umbral.app.UmbralApplication
import com.umbral.app.data.remote.CursoTandaDto
import com.umbral.app.data.remote.UmbralApi
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.Encabezado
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
    CatalogoCursos(cursos.orEmpty(), titulo = "Cursos", subtitulo = "Tus cursos matriculados y sus prácticas.",
        etiqueta = "catalogo-cursos",
        cabecera = {
            when {
                error -> ErrorConReintento("No se pudieron cargar tus cursos.", onReintentar = { intento++ })
                cursos == null -> CircularProgressIndicator()
                cursos.orEmpty().isEmpty() -> EstadoVacio("Sin cursos", "Aquí aparecerán tus matrículas activas.")
                else -> Unit
            }
        },
        regresar = {
            TextButton(onClick = volver) { Text("Volver a inicio") }
        },
    ) { curso -> TextButton(onClick = { practicar(curso.id) }) { Text("Ir a practicar →") } }
}

@Composable
internal fun CatalogoCursos(
    cursos: List<CursoTandaDto>,
    titulo: String,
    subtitulo: String,
    etiqueta: String,
    cursoInicial: Long? = null,
    cabecera: @Composable () -> Unit = {},
    regresar: @Composable () -> Unit = {},
    accion: @Composable (CursoTandaDto) -> Unit,
) {
    var abierto by rememberSaveable(cursoInicial) { mutableStateOf(cursoInicial) }
    var ubicacionInicialPendiente by rememberSaveable(cursoInicial) { mutableStateOf(cursoInicial != null) }
    val grilla = rememberLazyGridState()
    LaunchedEffect(cursos, cursoInicial) {
        val indice = cursos.indexOfFirst { it.id == cursoInicial }
        if (ubicacionInicialPendiente && indice >= 0) {
            grilla.scrollToItem(indice + 1)
            ubicacionInicialPendiente = false
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(132.dp),
        modifier = Modifier.fillMaxSize().testTag(etiqueta),
        state = grilla,
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                regresar()
                Encabezado(titulo, subtitulo)
                cabecera()
            }
        }
        itemsIndexed(cursos, key = { _, curso -> curso.id }) { indice, curso ->
            val expandido = abierto == curso.id
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = if (expandido) 5.dp else 1.dp),
            ) {
                Column(Modifier.clickable(role = Role.Button) {
                    abierto = if (expandido) null else curso.id
                }) {
                    ImagenCampus(
                        Modifier.fillMaxWidth().height(84.dp).clipToBounds(),
                        fotosCursos[indice % fotosCursos.size], tintasCursos[indice % tintasCursos.size],
                        intensidad = .55f,
                    )
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(curso.nombre, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall)
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                                Text(if (expandido) "−" else "+")
                            }
                        }
                    }
                }
                if (expandido) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (seccion in curso.secciones) {
                        Text("Sección ${seccion.nombre}", style = MaterialTheme.typography.titleSmall)
                        Text(seccion.docentes.joinToString().ifBlank { "Docente por asignar" },
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    accion(curso)
                }
            }
        }
    }
}
