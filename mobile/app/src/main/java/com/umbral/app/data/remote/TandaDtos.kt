package com.umbral.app.data.remote

import kotlinx.serialization.Serializable

@Serializable data class CursoTandaDto(val id: Long, val nombre: String)
@Serializable data class IniciarTandaDto(val cursoId: Long, val dificultad: String)
@Serializable data class ResponderTandaDto(val preguntaId: Long, val respuesta: String)
@Serializable data class TandaActivaDto(val practica: EstadoTandaDto? = null)
@Serializable data class PreguntaTandaDto(val id: Long, val enunciado: String, val opciones: List<String>)
@Serializable data class ErrorTandaDto(val preguntaId: Long, val enunciado: String, val respuesta: String, val correcta: Boolean = false)
@Serializable data class EstadoTandaDto(
    val id: Long,
    val curso: String,
    val dificultad: String,
    val respondidas: Int,
    val pregunta: PreguntaTandaDto? = null,
    val correctas: Int? = null,
    val errores: List<ErrorTandaDto> = emptyList(),
    val revision: List<ErrorTandaDto> = emptyList(),
)
@Serializable data class SolucionTandaDto(
    val respuestaCorrecta: String,
    val pasoAPaso: String,
    val explicacionErroresComunes: String? = null,
)

@Serializable data class ExplicacionTandaDto(
    val preguntaId: Long,
    val explicacion: String,
    val generadaPorIA: Boolean = false,
)
