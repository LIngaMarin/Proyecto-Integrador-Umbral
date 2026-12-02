package com.umbral.app.ui.alumno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbral.app.data.remote.CursoTandaDto
import com.umbral.app.data.remote.EstadoTandaDto
import com.umbral.app.data.remote.IniciarTandaDto
import com.umbral.app.data.remote.ResponderTandaDto
import com.umbral.app.data.remote.UmbralApi
import com.umbral.app.ui.common.contenedor
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

data class TandaUiState(
    val cargando: Boolean = false,
    val cursos: List<CursoTandaDto> = emptyList(),
    val tanda: EstadoTandaDto? = null,
    val error: String? = null,
    val soluciones: Map<Long, String> = emptyMap(),
    val explicaciones: Map<Long, String> = emptyMap(),
)

class TandaViewModel(
    private val api: UmbralApi,
    private val cerrarSesion: suspend () -> Unit,
) : ViewModel() {
    private val _estado = MutableStateFlow(TandaUiState())
    val estado = _estado.asStateFlow()

    /** Recupera el orden del servidor, incluso si la práctica empezó en el Campus. */
    fun cargar() = ejecutar {
        val activa = api.practicaActiva().practica
        val cursos = if (activa == null) api.cursosPractica() else emptyList()
        _estado.update { it.copy(cursos = cursos, tanda = activa, soluciones = emptyMap()) }
    }

    fun iniciar(cursoId: Long, nivel: String) = ejecutar {
        val creada = api.iniciarTanda(IniciarTandaDto(cursoId, nivel))
        _estado.update { it.copy(tanda = creada, soluciones = emptyMap()) }
    }

    fun cerrar(tandaId: Long) = ejecutar {
        api.cerrarTanda(tandaId)
        _estado.update { it.copy(tanda = null, soluciones = emptyMap()) }
        val cursos = api.cursosPractica()
        _estado.update { it.copy(cursos = cursos) }
    }

    fun responder(respuesta: String) {
        val tanda = _estado.value.tanda ?: return
        val pregunta = tanda.pregunta ?: return
        ejecutar {
            val siguiente = api.responderTanda(tanda.id, ResponderTandaDto(pregunta.id, respuesta))
            _estado.update { it.copy(tanda = siguiente) }
        }
    }

    fun solucion(preguntaId: Long) = ejecutar {
        val solucion = api.solucionTanda(preguntaId)
        val texto = listOfNotNull(
            "Respuesta: ${solucion.respuestaCorrecta}",
            solucion.pasoAPaso,
            solucion.explicacionErroresComunes,
        ).joinToString("\n")
        _estado.update { it.copy(soluciones = it.soluciones + (preguntaId to texto)) }
    }

    /** HU 53: pide a la IA una explicación guiada de la pregunta. */
    fun explicar(preguntaId: Long) = ejecutar {
        val explicacion = api.explicarTanda(preguntaId)
        _estado.update { it.copy(explicaciones = it.explicaciones + (preguntaId to explicacion.explicacion)) }
    }

    private fun ejecutar(operacion: suspend () -> Unit) {
        if (_estado.value.cargando) return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                operacion()
            } catch (error: CancellationException) {
                throw error
            } catch (error: HttpException) {
                if (error.code() == 401) cerrarSesion()
                val detalle = runCatching {
                    error.response()?.errorBody()?.string()?.let {
                        Json.parseToJsonElement(it).jsonObject["detail"]?.jsonPrimitive?.content
                    }
                }.getOrNull()
                _estado.update { it.copy(error = detalle ?: "No se pudo completar la solicitud (${error.code()}).") }
            } catch (_: IOException) {
                _estado.update { it.copy(error = "No se pudo conectar con el Campus. Intenta de nuevo.") }
            } catch (_: Exception) {
                _estado.update { it.copy(error = "El Campus devolvió una respuesta inesperada.") }
            } finally {
                _estado.update { it.copy(cargando = false) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = contenedor()
                TandaViewModel(app.api, app::cerrarSesion)
            }
        }
    }
}
