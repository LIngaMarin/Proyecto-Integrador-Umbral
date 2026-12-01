package com.umbral.app.ui.alumno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.umbral.app.domain.ResultadoCronometrado
import com.umbral.app.domain.ServiciosMovil
import com.umbral.app.domain.SimulacroCronometrado
import com.umbral.app.ui.common.contenedor
import com.umbral.app.ui.common.mensajeDe
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SimulacroUiState(
    val cantidad: Int = 10,
    val minutos: Int = 20,
    val cargando: Boolean = false,
    val simulacro: SimulacroCronometrado? = null,
    val actual: Int = 0,
    val respuestas: Map<Long, String> = emptyMap(),
    val segundosRestantes: Int = 0,
    val resultado: ResultadoCronometrado? = null,
    val error: String? = null,
) {
    val enCurso get() = simulacro != null && resultado == null
    val reloj get() = "%02d:%02d".format(segundosRestantes / 60, segundosRestantes % 60)
}

/**
 * HU 49: arma el simulacro en Spring, corre el cronómetro y entrega solo al terminar o al acabarse el tiempo.
 * La corrección la hace el servidor: la app nunca recibe las respuestas correctas antes de entregar.
 */
class SimulacroCronometroViewModel(private val servicios: ServiciosMovil) : ViewModel() {
    private val _estado = MutableStateFlow(SimulacroUiState())
    val estado: StateFlow<SimulacroUiState> = _estado.asStateFlow()
    val esDemo get() = servicios.esDemo
    private var reloj: Job? = null

    fun elegirCantidad(n: Int) = _estado.update { it.copy(cantidad = n) }
    fun elegirMinutos(n: Int) = _estado.update { it.copy(minutos = n) }

    fun empezar() {
        val s = _estado.value
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null, resultado = null) }
            servicios.armarSimulacro(s.cantidad, s.minutos)
                .onSuccess { sim ->
                    _estado.update {
                        it.copy(cargando = false, simulacro = sim, actual = 0, respuestas = emptyMap(),
                            segundosRestantes = sim.limiteSegundos)
                    }
                    iniciarReloj()
                }
                .onFailure { e -> _estado.update { it.copy(cargando = false, error = mensajeDe(e)) } }
        }
    }

    private fun iniciarReloj() {
        reloj?.cancel()
        reloj = viewModelScope.launch {
            while (_estado.value.segundosRestantes > 0 && _estado.value.enCurso) {
                delay(1_000)
                _estado.update { it.copy(segundosRestantes = (it.segundosRestantes - 1).coerceAtLeast(0)) }
            }
            if (_estado.value.enCurso) entregar() // se acabó el tiempo
        }
    }

    fun responder(preguntaId: Long, opcion: String) =
        _estado.update { it.copy(respuestas = it.respuestas + (preguntaId to opcion)) }

    fun irA(indice: Int) = _estado.update { s ->
        s.copy(actual = indice.coerceIn(0, (s.simulacro?.preguntas?.size ?: 1) - 1))
    }

    fun entregar() {
        val s = _estado.value
        val sim = s.simulacro ?: return
        if (s.cargando) return
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            servicios.entregarSimulacro(sim.id, s.respuestas)
                .onSuccess { r ->
                    reloj?.cancel()
                    _estado.update { it.copy(cargando = false, resultado = r) }
                }
                .onFailure { e -> _estado.update { it.copy(cargando = false, error = mensajeDe(e)) } }
        }
    }

    fun reiniciar() {
        reloj?.cancel()
        _estado.update { SimulacroUiState(cantidad = it.cantidad, minutos = it.minutos) }
    }

    companion object {
        val Factory = viewModelFactory { initializer { SimulacroCronometroViewModel(contenedor().servicios) } }
    }
}
