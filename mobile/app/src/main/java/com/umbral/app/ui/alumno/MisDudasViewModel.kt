package com.umbral.app.ui.alumno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbral.app.domain.MiDuda
import com.umbral.app.domain.SeccionCuenta
import com.umbral.app.domain.ServiciosMovil
import com.umbral.app.ui.common.contenedor
import com.umbral.app.ui.common.mensajeDe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MisDudasUiState(
    val cargando: Boolean = true,
    val dudas: List<MiDuda> = emptyList(),
    val secciones: List<SeccionCuenta> = emptyList(),
    val error: String? = null,
    // Formulario de nueva duda
    val formulario: Boolean = false,
    val seccion: SeccionCuenta? = null,
    val tema: String = "",
    val texto: String = "",
    val foto: ByteArray? = null,
    val enviando: Boolean = false,
    val aviso: String? = null,
    // Respuesta abierta
    val respuestas: Map<Long, String> = emptyMap(),
) {
    val puedeEnviar get() = seccion != null && tema.isNotBlank() && texto.isNotBlank() && !enviando
}

/** HU 59 y 60: el alumno envía su duda (con foto opcional) y ve si está pendiente o respondida. */
class MisDudasViewModel(private val servicios: ServiciosMovil) : ViewModel() {
    private val _estado = MutableStateFlow(MisDudasUiState())
    val estado: StateFlow<MisDudasUiState> = _estado.asStateFlow()
    val esDemo get() = servicios.esDemo

    init { cargar() }

    fun cargar() {
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            val dudas = servicios.misDudas()
            val secciones = servicios.seccionesAlumno()
            _estado.update { s ->
                s.copy(
                    cargando = false,
                    dudas = dudas.getOrDefault(emptyList()),
                    secciones = secciones.getOrDefault(emptyList()),
                    seccion = s.seccion ?: secciones.getOrNull()?.firstOrNull(),
                    error = (dudas.exceptionOrNull() ?: secciones.exceptionOrNull())?.let(::mensajeDe),
                )
            }
        }
    }

    fun abrirFormulario(abrir: Boolean) = _estado.update { it.copy(formulario = abrir, aviso = null) }
    fun elegirSeccion(s: SeccionCuenta) = _estado.update { it.copy(seccion = s) }
    fun cambiarTema(t: String) = _estado.update { it.copy(tema = t.take(255)) }
    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t.take(4000)) }
    fun ponerFoto(bytes: ByteArray?, error: String? = null) = _estado.update { it.copy(foto = bytes, aviso = error) }

    fun enviar() {
        val s = _estado.value
        val seccion = s.seccion ?: return
        if (!s.puedeEnviar) return
        viewModelScope.launch {
            _estado.update { it.copy(enviando = true, aviso = null) }
            servicios.enviarDuda(seccion, s.tema, s.texto, s.foto)
                .onSuccess {
                    _estado.update { it.copy(enviando = false, formulario = false, tema = "", texto = "", foto = null,
                        aviso = "Duda enviada a tu docente") }
                    cargar()
                }
                .onFailure { e ->
                    val mensaje = if ((e as? com.umbral.app.domain.ErrorUmbral.Servidor)?.codigo == 415)
                        "La foto debe ser JPEG o PNG de hasta 2 MB" else mensajeDe(e)
                    _estado.update { it.copy(enviando = false, aviso = mensaje) }
                }
        }
    }

    /** Muestra la respuesta del docente debajo de la duda. */
    fun verRespuesta(id: Long) {
        if (_estado.value.respuestas.containsKey(id)) return
        viewModelScope.launch {
            val texto = servicios.respuestaDeDuda(id).getOrElse { "Todavía no hay respuesta." }
            _estado.update { it.copy(respuestas = it.respuestas + (id to texto)) }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { MisDudasViewModel(contenedor().servicios) } }
    }
}
