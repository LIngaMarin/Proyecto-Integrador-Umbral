package com.umbral.app.data.remote

import com.umbral.app.domain.ClaseAbierta
import com.umbral.app.domain.ConfirmacionQr
import com.umbral.app.domain.DetalleCronometrado
import com.umbral.app.domain.MiDuda
import com.umbral.app.domain.PreguntaCronometrada
import com.umbral.app.domain.QrClase
import com.umbral.app.domain.ResultadoCronometrado
import com.umbral.app.domain.SeccionCuenta
import com.umbral.app.domain.SimulacroCronometrado
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// DTOs de las rutas nuevas de Spring (MovilExtrasController, AsistenciaWebController, CuentaController).

@Serializable data class EscanearQrRequest(val token: String)
@Serializable data class ConfirmacionQrDto(
    val claseId: Long, val titulo: String, val registrado: String, val yaRegistrada: Boolean, val mensaje: String = "",
)
@Serializable data class QrClaseDto(val claseId: Long, val token: String, val segundos: Long)

/** clases_web llega con las columnas tal cual (snake_case). */
@Serializable data class ClaseWebDto(
    val id: Long, val titulo: String,
    @SerialName("seccion_id") val seccionId: Long,
    val fin: String, val cerrada: Boolean = false,
)
@Serializable data class CrearClaseRequest(val seccionId: Long, val titulo: String, val fin: String)

@Serializable data class SeccionCuentaDto(
    val id: Long, val nombre: String? = null, val curso: String? = null,
    @SerialName("docente_id") val docenteId: Long? = null, val docente: String? = null,
)
@Serializable data class CuentaSeccionesDto(val secciones: List<SeccionCuentaDto> = emptyList())

@Serializable data class ArmarSimulacroRequest(val cantidad: Int, val minutos: Int)
@Serializable data class PreguntaSimulacroDto(val id: Long, val enunciado: String, val tema: String, val opciones: List<String>)
@Serializable data class SimulacroPracticaDto(val id: Long, val limiteSegundos: Int, val preguntas: List<PreguntaSimulacroDto>)
@Serializable data class EntregarSimulacroRequest(val respuestas: Map<String, String>)
@Serializable data class DetalleSimulacroDto(
    val preguntaId: Long, val tema: String, val respuesta: String? = null, val correcta: String, val acierto: Boolean,
)
@Serializable data class ResultadoSimulacroPracticaDto(
    val correctas: Int, val total: Int, val puntaje: Double, val fueraDeTiempo: Boolean,
    val detalle: List<DetalleSimulacroDto> = emptyList(),
)

@Serializable data class RegistrarDudaRequest(val docenteId: Long, val seccionId: Long, val tema: String, val texto: String)
@Serializable data class MiDudaDto(
    val id: Long, val texto: String, val estado: String, val respuestaId: Long? = null,
    val fecha: String = "", val tema: String? = null,
)

fun ConfirmacionQrDto.aDominio() = ConfirmacionQr(claseId, titulo, registrado.take(16).replace('T', ' '), yaRegistrada, mensaje)
fun QrClaseDto.aDominio() = QrClase(claseId, token, segundos)
fun ClaseWebDto.aDominio() = ClaseAbierta(id, titulo, seccionId, fin.take(16).replace('T', ' '))
fun SeccionCuentaDto.aDominio() = SeccionCuenta(id, nombre ?: "Sección $id", curso ?: "", docenteId, docente)
fun SimulacroPracticaDto.aDominio() = SimulacroCronometrado(id, limiteSegundos,
    preguntas.map { PreguntaCronometrada(it.id, it.enunciado, it.tema, it.opciones) })
fun ResultadoSimulacroPracticaDto.aDominio() = ResultadoCronometrado(correctas, total, puntaje, fueraDeTiempo,
    detalle.map { DetalleCronometrado(it.preguntaId, it.tema, it.respuesta, it.correcta, it.acierto) })
fun MiDudaDto.aDominio() = MiDuda(id, tema ?: "Sin tema", texto, fecha.take(16).replace('T', ' '),
    respondida = respuestaId != null, resuelta = estado == "RESUELTA")
