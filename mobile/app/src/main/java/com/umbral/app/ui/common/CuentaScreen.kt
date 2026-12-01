package com.umbral.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbral.app.AppContainer
import com.umbral.app.data.remote.CuentaDto
import com.umbral.app.data.remote.ContactoDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

private data class CuentaEstado(
    val cuenta: CuentaDto? = null,
    val enCurso: Boolean = false,
    val error: String? = null,
    val guardado: Boolean = false,
)

private class CuentaViewModel(private val app: AppContainer) : ViewModel() {
    private val _estado = MutableStateFlow(CuentaEstado())
    val estado = _estado.asStateFlow()

    init { cargar() }

    fun cargar() = solicitar { CuentaEstado(cuenta = app.api.cuenta()) }

    fun tema() {
        val cuenta = _estado.value.cuenta ?: return
        val nuevo = if (cuenta.perfil.tema_campus == "oscuro") "claro" else "oscuro"
        solicitar {
            app.guardarTema(nuevo)
            CuentaEstado(cuenta = cuenta.copy(perfil = cuenta.perfil.copy(tema_campus = nuevo)))
        }
    }

    fun iniciarEdicion() {
        _estado.value = _estado.value.copy(error = null, guardado = false)
    }

    fun guardar(telefono: String, intereses: String) {
        val cuenta = _estado.value.cuenta ?: return
        val datos = cuenta.perfil.copy(telefono = telefono.trim(), intereses = intereses.trim())
        solicitar {
            app.api.actualizarContacto(datos)
            CuentaEstado(cuenta = cuenta.copy(perfil = datos), guardado = true)
        }
    }

    private fun solicitar(accion: suspend () -> CuentaEstado) {
        val anterior = _estado.value
        if (anterior.enCurso) return
        _estado.value = anterior.copy(enCurso = true, error = null, guardado = false)
        viewModelScope.launch {
            try {
                _estado.value = accion()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is HttpException && error.code() == 401) app.cerrarSesion()
                _estado.value = anterior.copy(error = "No se pudieron cargar o guardar los datos. Inténtalo de nuevo.")
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { CuentaViewModel(contenedor()) } }
    }
}

@Composable
fun CuentaScreen(onVolver: (() -> Unit)?) {
    val vm: CuentaViewModel = viewModel(factory = CuentaViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()
    var editar by rememberSaveable { mutableStateOf(false) }
    var telefono by rememberSaveable { mutableStateOf("") }
    var intereses by rememberSaveable { mutableStateOf("") }
    val cuenta = estado.cuenta

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (onVolver != null) TextButton(onClick = onVolver, enabled = !estado.enCurso) { Text("Volver") }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))) {
            ImagenCampus(Modifier.matchParentSize())
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Mi cuenta", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                cuenta?.email?.let { Text(it, color = Color.White) }
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                cuenta != null -> {
                    Tarjeta {
                        Text("Apariencia", style = MaterialTheme.typography.titleLarge)
                        Text("La preferencia se guarda en tu cuenta.")
                        TextButton(onClick = vm::tema, enabled = !estado.enCurso) {
                            Text(if (cuenta.perfil.tema_campus == "oscuro") "Activar modo claro" else "Activar modo oscuro")
                        }
                    }
                    Tarjeta {
                        Text("Contacto e intereses", style = MaterialTheme.typography.titleLarge)
                        DatoGuardado("Teléfono", cuenta.perfil.telefono)
                        DatoGuardado("Mis intereses", cuenta.perfil.intereses)
                        Button(enabled = !estado.enCurso, onClick = {
                            vm.iniciarEdicion()
                            telefono = cuenta.perfil.telefono
                            intereses = cuenta.perfil.intereses
                            editar = true
                        }) { Text("Actualizar datos") }
                        if (estado.guardado && !editar) Text("Cambios guardados.")
                    }
                    TextButton(onClick = vm::cargar, enabled = !estado.enCurso) { Text("Recargar datos") }
                    if (estado.error != null && !editar && !estado.guardado) {
                        Text(estado.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }
                estado.enCurso -> CircularProgressIndicator()
                else -> ErrorConReintento(estado.error.orEmpty(), vm::cargar)
            }
        }
    }

    if (editar && !estado.guardado) {
        AlertDialog(
            onDismissRequest = { if (!estado.enCurso) editar = false },
            title = { Text("Actualizar datos") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(telefono, { if (it.length <= 30) telefono = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Teléfono") }, singleLine = true,
                        enabled = !estado.enCurso, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(intereses, { if (it.length <= 250) intereses = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Intereses") }, minLines = 2,
                        enabled = !estado.enCurso)
                    if (estado.error != null) Text(estado.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(enabled = !estado.enCurso, onClick = { vm.guardar(telefono, intereses) }) {
                    Text(if (estado.enCurso) "Guardando…" else "Guardar cambios")
                }
            },
            dismissButton = { TextButton(onClick = { editar = false }, enabled = !estado.enCurso) { Text("Cancelar") } },
        )
    }
    LaunchedEffect(estado.guardado) {
        if (estado.guardado) editar = false
    }
}

@Composable
private fun DatoGuardado(etiqueta: String, valor: String) {
    Text(etiqueta, style = MaterialTheme.typography.labelMedium)
    Text(valor.ifBlank { "Sin registrar" }, fontWeight = FontWeight.SemiBold)
}
