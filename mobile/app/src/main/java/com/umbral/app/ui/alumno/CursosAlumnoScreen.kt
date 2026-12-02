package com.umbral.app.ui.alumno

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.umbral.app.UmbralApplication
import com.umbral.app.data.remote.CursoTandaDto
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Tinta
import kotlinx.coroutines.CancellationException

private val tintasCursos = listOf(
    Color(0xFF5276AC), Color(0xFF2D8371), Color(0xFF996619), Color(0xFFAA5149), Color(0xFF805DA7),
    Color(0xFF387D9C), Color(0xFF67813B), Color(0xFFA45587), Color(0xFF8B693E), Color(0xFF626F9E),
)

/** Cursos del alumno en tarjetas; cada una lleva directo a practicar ese curso. */
@Composable
fun CursosAlumnoScreen(practicar: (Long) -> Unit, modifier: Modifier = Modifier) {
    val api = (LocalContext.current.applicationContext as UmbralApplication).container.api
    var cursos by remember { mutableStateOf<List<CursoTandaDto>?>(null) }
    var error by remember { mutableStateOf(false) }
    var intento by remember { mutableIntStateOf(0) }
    LaunchedEffect(intento) {
        error = false
        try {
            cursos = api.cursosPractica()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = true
        }
    }
    Column(modifier.fillMaxSize().background(Fondo)) {
        Encabezado("Cursos", "Tus cursos matriculados y sus prácticas")
        val lista = cursos
        when {
            error -> ErrorConReintento("No se pudieron cargar tus cursos.", { intento++ }, Modifier.padding(16.dp))
            lista == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            lista.isEmpty() -> EstadoVacio("Sin cursos", "Todavía no tienes cursos asignados.")
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(lista, key = { _, c -> c.id }) { i, curso ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            Box(Modifier.width(8.dp).fillMaxHeight().background(tintasCursos[i % tintasCursos.size]))
                            Row(
                                Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    curso.nombre,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Button(
                                    onClick = { practicar(curso.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Luz, contentColor = Tinta),
                                ) { Text("Practicar", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }
}
