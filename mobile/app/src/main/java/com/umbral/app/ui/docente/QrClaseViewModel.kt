package com.umbral.app.ui.docente

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbral.app.domain.ClaseAbierta
import com.umbral.app.domain.QrClase
import com.umbral.app.domain.SeccionCuenta
import com.umbral.app.domain.ServiciosMovil
import com.umbral.app.ui.common.contenedor
import com.umbral.app.ui.common.mensajeDe
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QrClaseUiState(
    val cargando: Boolean = true,
    val clases: List<ClaseAbierta> = emptyList(),
    val secciones: List<SeccionCuenta> = emptyList(),
    val seccionElegida: Long? = null,
    val titulo: String = "",
    val minutos: Int = 90,
    val clase: ClaseAbierta? = null,
    val qr: QrClase? = null,
    val error: String? = null,
)

/**
 * HU 43: el docente abre una clase y muestra un QR que cambia cada pocos segundos
 * (Spring lo firma y lo hace vencer), para que una foto compartida no sirva después.
 */
class QrClaseViewModel(private val servicios: ServiciosMovil) : ViewModel() {
    private val _estado = MutableStateFlow(QrClaseUiState())
    val estado: StateFlow<QrClaseUiState> = _estado.asStateFlow()
    val esDemo get() = servicios.esDemo
    private var renovacion: Job? = null

    init { cargar() }

    fun cargar() {
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            val clases = servicios.clasesAbiertas()
            val secciones = servicios.seccionesDocente()
            _estado.update { s ->
                s.copy(
                    cargando = false,
                    clases = clases.getOrDefault(emptyList()),
                    secciones = secciones.getOrDefault(emptyList()),
                    seccionElegida = s.seccionElegida ?: secciones.getOrNull()?.firstOrNull()?.id,
                    error = (clases.exceptionOrNull() ?: secciones.exceptionOrNull())?.let(::mensajeDe),
                )
            }
        }
    }

    fun elegirSeccion(id: Long) = _estado.update { it.copy(seccionElegida = id) }
    fun cambiarTitulo(t: String) = _estado.update { it.copy(titulo = t.take(150)) }
    fun elegirMinutos(m: Int) = _estado.update { it.copy(minutos = m) }

    fun crearYMostrar() {
        val s = _estado.value
        val seccion = s.seccionElegida ?: return
        viewModelScope.launch {
            _estado.update { it.copy(error = null) }
            servicios.crearClase(seccion, s.titulo.ifBlank { "Clase del día" }, s.minutos)
                .onSuccess { mostrar(it); cargar() }
                .onFailure { e -> _estado.update { it.copy(error = mensajeDe(e)) } }
        }
    }

    /** Pide un QR nuevo y lo renueva 20 s antes de que venza mientras la pantalla esté abierta. */
    fun mostrar(clase: ClaseAbierta) {
        renovacion?.cancel()
        _estado.update { it.copy(clase = clase, qr = null, error = null) }
        renovacion = viewModelScope.launch {
            while (isActive) {
                val espera = servicios.qrDeClase(clase.id).fold(
                    onSuccess = { qr -> _estado.update { it.copy(qr = qr) }; (qr.segundos - 20).coerceAtLeast(10) * 1_000 },
                    onFailure = { e -> _estado.update { it.copy(error = mensajeDe(e)) }; 15_000L },
                )
                delay(espera)
            }
        }
    }

    fun cerrarQr() {
        renovacion?.cancel()
        _estado.update { it.copy(clase = null, qr = null) }
    }

    companion object {
        val Factory = viewModelFactory { initializer { QrClaseViewModel(contenedor().servicios) } }
    }
}
