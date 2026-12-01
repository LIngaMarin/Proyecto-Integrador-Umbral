package com.umbral.app.ui.alumno

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.domain.MiDuda
import com.umbral.app.ui.common.AvisoDemo
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.EstadoVacio
import com.umbral.app.ui.common.Etiqueta
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.common.comprimirFoto
import com.umbral.app.ui.common.uriParaFoto
import com.umbral.app.ui.theme.AcentoOscuro
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Primario
import com.umbral.app.ui.theme.Tinta
import com.umbral.app.ui.theme.TextoSuave

/** HU 59 y 60: mis dudas con su estado y el formulario para enviar una nueva con foto. */
@Composable
fun MisDudasScreen(onVolver: () -> Unit, modifier: Modifier = Modifier) {
    val vm: MisDudasViewModel = viewModel(factory = MisDudasViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().background(Fondo)) {
        TextButton(onClick = onVolver, modifier = Modifier.padding(horizontal = 8.dp)) { Text("← Volver") }
        Encabezado("Mis dudas", "Pregunta a tu docente, también con una foto")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.esDemo) item { AvisoDemo() }
            estado.aviso?.let { item { Etiqueta(it, Tinta) } }
            item {
                if (estado.formulario) FormularioDuda(estado, vm)
                else Button(
                    onClick = { vm.abrirFormulario(true) }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Primario),
                ) { Text("+ Nueva duda") }
            }
            estado.error?.let { item { ErrorConReintento(it, onReintentar = vm::cargar) } }
            if (!estado.cargando && estado.error == null && estado.dudas.isEmpty()) {
                item { EstadoVacio("Sin dudas", "Cuando envíes una duda verás aquí si ya te respondieron.") }
            }
            if (estado.dudas.isNotEmpty()) item { TituloSeccion("Enviadas") }
            items(estado.dudas, key = { it.id }) { d ->
                DudaCard(d, estado.respuestas[d.id], onVer = { vm.verRespuesta(d.id) })
            }
        }
    }
}

@Composable
private fun DudaCard(d: MiDuda, respuesta: String?, onVer: () -> Unit) {
    Tarjeta(modifier = Modifier.clickable(enabled = d.respondida, onClick = onVer)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(d.tema, fontWeight = FontWeight.Bold)
            when {
                d.resuelta -> Etiqueta("Resuelta", AcentoOscuro)
                d.respondida -> Etiqueta("Respondida", AcentoOscuro)
                else -> Etiqueta("Pendiente", Luz, Tinta)
            }
        }
        Text(d.texto, style = MaterialTheme.typography.bodyMedium)
        Text(d.fecha, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        if (d.respondida && respuesta == null) Text("Toca para ver la respuesta", style = MaterialTheme.typography.labelMedium, color = Primario)
        respuesta?.let { Text("Docente: $it", style = MaterialTheme.typography.bodyMedium, color = Tinta, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun FormularioDuda(estado: MisDudasUiState, vm: MisDudasViewModel) {
    val context = LocalContext.current
    val uriCamara = remember { uriParaFoto(context) }
    fun cargarFoto(uri: Uri?) {
        if (uri == null) return
        val bytes = comprimirFoto(context, uri)
        vm.ponerFoto(bytes, if (bytes == null) "No se pudo leer la foto" else null)
    }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cargarFoto(uriCamara) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> cargarFoto(uri) }

    Tarjeta {
        Text("Nueva duda", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (estado.secciones.isEmpty()) Text("No tienes secciones con docente asignado.", color = TextoSuave)
        estado.secciones.forEach { s ->
            FilterChip(selected = estado.seccion?.id == s.id, onClick = { vm.elegirSeccion(s) }, label = { Text(s.etiqueta) })
        }
        OutlinedTextField(estado.tema, vm::cambiarTema, label = { Text("Tema (ej. Fracciones)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(estado.texto, vm::cambiarTexto, label = { Text("¿Qué no entiendes?") }, minLines = 3,
            modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { camara.launch(uriCamara) }) { Text("📷 Tomar foto") }
            OutlinedButton(onClick = {
                galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("🖼 Galería") }
        }
        estado.foto?.let { bytes ->
            val imagen = remember(bytes) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
            imagen?.let {
                Image(it, contentDescription = "Foto de la duda", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(180.dp))
            }
            TextButton(onClick = { vm.ponerFoto(null) }) { Text("Quitar foto (${bytes.size / 1024} KB)") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { vm.abrirFormulario(false) }) { Text("Cancelar") }
            Button(
                onClick = vm::enviar, enabled = estado.puedeEnviar,
                colors = ButtonDefaults.buttonColors(containerColor = Primario),
            ) { Text(if (estado.enviando) "Enviando…" else "Enviar") }
        }
    }
}
