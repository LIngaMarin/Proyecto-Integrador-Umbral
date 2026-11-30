package com.umbral.app.ui.alumno

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.umbral.app.ui.common.ErrorConReintento
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.R
import com.umbral.app.domain.Usuario
import com.umbral.app.domain.nombreDia
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TarjetaDato
import com.umbral.app.ui.common.TituloSeccion

private val margenH = Modifier.padding(horizontal = 16.dp)

@Composable
fun InicioAlumnoScreen(
    usuario: Usuario,
    onIrAPractica: () -> Unit,
    onIrAHorario: () -> Unit,
    onCuenta: (() -> Unit)?,
    onSalir: () -> Unit,
) {
    val vm: InicioAlumnoViewModel = viewModel(factory = InicioAlumnoViewModel.Factory)
    val estado by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                onCuenta?.let { TextButton(onClick = it) { Text("Mi cuenta") } }
                TextButton(onClick = onSalir) { Text("Salir") }
            }
        }
        item {
            Box(margenH.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
                Image(painterResource(R.drawable.inicio_estudio), contentDescription = null,
                    modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    listOf(Color(0xFF101B3B), Color(0xC2101B3B)),
                )))
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hola, ${usuario.nombre}", color = Color.White, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    Text("Organiza tu semana y practica a tu ritmo.", color = Color.White)
                    Button(onClick = onIrAPractica) { Text("Ir a prácticas") }
                    TextButton(onClick = onIrAHorario) { Text("Ver mi horario", color = Color.White) }
                }
            }
        }
        val errorCarga = estado.error
        if (errorCarga != null) {
            item { ErrorConReintento(errorCarga, onReintentar = { vm.cargar() }, modifier = margenH) }
        }

        item {
            Column(modifier = margenH, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TarjetaDato(
                    valor = "${estado.avancePct}%",
                    etiqueta = "Avance semanal",
                    modifier = Modifier.fillMaxWidth(),
                )
                Tarjeta {
                    Text("Próxima clase", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    val clase = estado.proximaClase
                    if (clase == null) {
                        Text("No tienes clases programadas.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(clase.curso, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${nombreDia(clase.dia)} · ${clase.horaInicio} – ${clase.horaFin} · ${clase.aula}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            if (estado.cargando) {
                CircularProgressIndicator(modifier = margenH)
            }
        }

        item { TituloSeccion("Temas para reforzar", modifier = margenH) }

        if (!estado.cargando && estado.error == null && estado.temasDebiles.isEmpty()) {
            item {
                EstadoVacio(
                    titulo = "Sin temas pendientes",
                    detalle = "Sigue practicando para ver tus avances.",
                    modifier = margenH,
                )
            }
        }

        items(estado.temasDebiles) { tema ->
            Tarjeta(modifier = margenH.clickable(onClick = onIrAPractica)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(tema.tema, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Acierto ${tema.aciertoPct}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Practicar ›", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
