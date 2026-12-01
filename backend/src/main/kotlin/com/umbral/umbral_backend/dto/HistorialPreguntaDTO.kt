package com.umbral.umbral_backend.dto

import com.umbral.umbral_backend.model.Dificultad
import com.umbral.umbral_backend.model.EstadoPregunta
import java.time.LocalDateTime

/** HU 23: una fila del historial de preguntas aprobadas y rechazadas. */
data class HistorialPreguntaDTO(
    val id: Long,
    val preguntaId: Long,
    val enunciado: String,
    val tema: String,
    val dificultad: Dificultad,
    val decision: EstadoPregunta,
    val motivo: String?,
    val fecha: LocalDateTime
)
