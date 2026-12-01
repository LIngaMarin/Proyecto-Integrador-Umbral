package com.umbral.app.ui.docente

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.ui.common.AvisoDemo
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.common.generarQr
import com.umbral.app.ui.theme.ErrorRojo
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.theme.Primario
import com.umbral.app.ui.theme.TextoSuave

/** HU 43: el docente muestra el QR de asistencia de su clase. */
@Composable
fun QrClaseScreen(onVolver: () -> Unit, modifier: Modifier = Modifier) {
    val vm: QrClaseViewModel = viewModel(factory = QrClaseViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().background(Fondo)) {
        TextButton(
            onClick = { if (estado.clase != null) vm.cerrarQr() else onVolver() },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text("← Volver") }
        Encabezado("Asistencia por QR", estado.clase?.titulo ?: "Elige o abre una clase")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.esDemo) item { AvisoDemo() }
            estado.error?.let { item { Text(it, color = ErrorRojo) } }
            val clase = estado.clase
            if (clase != null) {
                item { QrVisible(estado) }
            } else {
                if (estado.clases.isNotEmpty()) {
                    item { TituloSeccion("Clases abiertas") }
                    items(estado.clases, key = { it.id }) { c ->
                        Tarjeta {
                            Text(c.titulo, fontWeight = FontWeight.Bold)
                            Text("Termina: ${c.fin}", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                            Button(onClick = { vm.mostrar(c) }, colors = ButtonDefaults.buttonColors(containerColor = Primario)) {
                                Text("Mostrar QR")
                            }
                        }
                    }
                }
                item { NuevaClase(estado, vm) }
            }
        }
    }
}

@Composable
private fun QrVisible(estado: QrClaseUiState) {
    val qr = estado.qr
    val portapapeles = LocalClipboardManager.current
    Tarjeta {
        if (qr == null) {
            Text("Generando QR…")
        } else {
            val imagen = remember(qr.codigo) { generarQr(qr.codigo) }
            Image(imagen, contentDescription = "Código QR de asistencia",
                modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            Text("Se renueva solo cada ${qr.segundos - 20} s. Los alumnos lo escanean desde Más › Asistencia.",
                style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            OutlinedButton(onClick = { portapapeles.setText(AnnotatedString(qr.codigo)) }) {
                Text("Copiar código (para probar sin cámara)")
            }
        }
    }
}

@Composable
private fun NuevaClase(estado: QrClaseUiState, vm: QrClaseViewModel) {
    Tarjeta {
        Text("Abrir una clase ahora", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (estado.secciones.isEmpty() && !estado.cargando) Text("No tienes secciones asignadas.", color = TextoSuave)
        estado.secciones.forEach { s ->
            FilterChip(selected = estado.seccionElegida == s.id, onClick = { vm.elegirSeccion(s.id) },
                label = { Text("${s.curso} · ${s.nombre}") })
        }
        OutlinedTextField(estado.titulo, vm::cambiarTitulo, label = { Text("Tema de la clase") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Dura:")
            listOf(45, 90, 120).forEach { m ->
                FilterChip(selected = estado.minutos == m, onClick = { vm.elegirMinutos(m) }, label = { Text("$m min") })
            }
        }
        Button(
            onClick = vm::crearYMostrar, enabled = estado.seccionElegida != null,
            colors = ButtonDefaults.buttonColors(containerColor = Primario), modifier = Modifier.fillMaxWidth(),
        ) { Text("Abrir clase y mostrar QR") }
    }
}
