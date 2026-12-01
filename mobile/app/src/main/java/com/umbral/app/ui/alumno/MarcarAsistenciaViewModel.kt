package com.umbral.app.ui.alumno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbral.app.domain.ConfirmacionQr
import com.umbral.app.domain.ServiciosMovil
import com.umbral.app.ui.common.contenedor
import com.umbral.app.ui.common.mensajeQr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MarcarAsistenciaUiState(
    val codigo: String = "",
    val enviando: Boolean = false,
    val confirmacion: ConfirmacionQr? = null,
    val error: String? = null,
    val historial: List<ConfirmacionQr> = emptyList(),
)

/** HU 62: el alumno escanea el QR del docente y ve la confirmación o el motivo del rechazo. */
class MarcarAsistenciaViewModel(private val servicios: ServiciosMovil) : ViewModel() {
    private val _estado = MutableStateFlow(MarcarAsistenciaUiState())
    val estado: StateFlow<MarcarAsistenciaUiState> = _estado.asStateFlow()
    val esDemo get() = servicios.esDemo

    init { cargarHistorial() }

    fun cambiarCodigo(texto: String) = _estado.update { it.copy(codigo = texto, error = null) }

    /** Al escanear se registra directo; al pegar el código, el alumno pulsa Registrar. */
    fun registrar(codigo: String = _estado.value.codigo) {
        val limpio = codigo.trim()
        if (limpio.isEmpty() || _estado.value.enviando) return
        viewModelScope.launch {
            _estado.update { it.copy(codigo = limpio, enviando = true, error = null, confirmacion = null) }
            servicios.registrarAsistenciaQr(limpio)
                .onSuccess { c ->
                    _estado.update { it.copy(enviando = false, confirmacion = c, codigo = "") }
                    cargarHistorial()
                }
                .onFailure { e -> _estado.update { it.copy(enviando = false, error = mensajeQr(e)) } }
        }
    }

    fun errorEscaner(mensaje: String) = _estado.update { it.copy(error = mensaje) }

    private fun cargarHistorial() {
        viewModelScope.launch {
            servicios.historialQr().onSuccess { lista -> _estado.update { it.copy(historial = lista) } }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { MarcarAsistenciaViewModel(contenedor().servicios) } }
    }
}
