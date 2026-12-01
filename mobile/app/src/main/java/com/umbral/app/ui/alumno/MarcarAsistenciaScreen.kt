package com.umbral.app.ui.alumno

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.umbral.app.ui.common.AvisoDemo
import com.umbral.app.ui.common.Encabezado
import com.umbral.app.ui.common.Tarjeta
import com.umbral.app.ui.common.TituloSeccion
import com.umbral.app.ui.theme.Acento
import com.umbral.app.ui.theme.AcentoContenedor
import com.umbral.app.ui.theme.ErrorRojo
import com.umbral.app.ui.theme.Fondo
import com.umbral.app.ui.theme.Primario
import com.umbral.app.ui.theme.PrimarioContenedor
import com.umbral.app.ui.theme.Tinta

/** HU 62: escanear el QR del docente (o pegar el código) y ver la confirmación. */
@Composable
fun MarcarAsistenciaScreen(onVolver: () -> Unit, modifier: Modifier = Modifier) {
    val vm: MarcarAsistenciaViewModel = viewModel(factory = MarcarAsistenciaViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun escanear() {
        val opciones = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, opciones).startScan()
            .addOnSuccessListener { codigo -> codigo.rawValue?.let { vm.registrar(it) } }
            .addOnFailureListener { vm.errorEscaner("No se pudo abrir el escáner. Pega el código que muestra el docente.") }
    }

    Column(modifier.fillMaxSize().background(Fondo)) {
        TextButton(onClick = onVolver, modifier = Modifier.padding(horizontal = 8.dp)) { Text("← Volver") }
        Encabezado("Asistencia", "Escanea el QR que muestra tu docente")
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (vm.esDemo) item { AvisoDemo("en la demo vale cualquier código que empiece con UMB1.") }
            item {
                Button(
                    onClick = { escanear() },
                    enabled = !estado.enviando,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Primario),
                ) { Text(if (estado.enviando) "Registrando…" else "📷  Escanear QR") }
            }
            item {
                Tarjeta {
                    Text("¿Sin cámara? Pega el código", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = estado.codigo,
                        onValueChange = vm::cambiarCodigo,
                        label = { Text("Código UMB1…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { vm.registrar() },
                        enabled = estado.codigo.isNotBlank() && !estado.enviando,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Registrar") }
                }
            }
            estado.confirmacion?.let { c ->
                item {
                    Column(
                        Modifier.fillMaxWidth().background(AcentoContenedor, RoundedCornerShape(16.dp)).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("✓ ${c.mensaje}", style = MaterialTheme.typography.titleMedium, color = Tinta, fontWeight = FontWeight.Bold)
                        Text(c.titulo, color = Tinta)
                        Text("Registrado: ${c.registrado}", style = MaterialTheme.typography.bodySmall, color = Tinta)
                        if (!c.yaRegistrada) Text("Tu apoderado recibirá el aviso.", style = MaterialTheme.typography.bodySmall, color = Tinta)
                    }
                }
            }
            estado.error?.let { e ->
                item {
                    Text(
                        e,
                        Modifier.fillMaxWidth().background(PrimarioContenedor, RoundedCornerShape(16.dp)).padding(16.dp),
                        color = ErrorRojo,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (estado.historial.isNotEmpty()) {
                item { TituloSeccion("Mis asistencias por QR") }
                items(estado.historial) { h ->
                    Tarjeta {
                        Text(h.titulo, fontWeight = FontWeight.SemiBold)
                        Text(h.registrado, style = MaterialTheme.typography.bodySmall, color = Acento)
                    }
                }
            }
        }
    }
}
