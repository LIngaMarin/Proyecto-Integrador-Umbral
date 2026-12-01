package com.umbral.app.ui.alumno

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.umbral.app.ui.common.Tarjeta

@Composable
fun HistorialTandasScreen(vm: TandaViewModel, volver: () -> Unit) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    var expandida by rememberSaveable { mutableStateOf<Long?>(null) }
    var descarga by rememberSaveable { mutableStateOf<Long?>(null) }
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val id = descarga
        if (uri != null && id != null) vm.guardarPdf(id, uri, resolver)
        descarga = null
    }
    LaunchedEffect(vm) { vm.cargarHistorial() }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick = volver) { Text("Volver") }
            Text("Historial de prácticas", style = MaterialTheme.typography.headlineSmall)
            estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            estado.mensaje?.let { Text(it) }
            if (!estado.cargando && estado.historial.isEmpty() && estado.error == null) {
                Text("Aún no tienes prácticas completadas.")
            }
        }
        items(estado.historial, key = { it.id }) { ronda ->
            Tarjeta(Modifier.fillMaxWidth()) {
                val abierta = expandida == ronda.id
                TextButton(onClick = { expandida = if (abierta) null else ronda.id }) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Práctica de ${ronda.curso}", style = MaterialTheme.typography.titleMedium)
                        val fecha = ronda.fecha.substringBefore('T').split('-').reversed().joinToString("/")
                        Text("$fecha · ${ronda.fecha.substringAfter('T', "").take(5)}")
                        Text("${ronda.correctas}/${ronda.total}")
                    }
                }
                if (abierta) {
                    GraficoRonda(ronda.correctas, ronda.total)
                    Button(onClick = { descarga = ronda.id; guardar.launch("umbral-practica-${ronda.id}.pdf") },
                        enabled = !estado.cargando) { Text("Descargar solucionario PDF") }
                }
            }
        }
    }
}
