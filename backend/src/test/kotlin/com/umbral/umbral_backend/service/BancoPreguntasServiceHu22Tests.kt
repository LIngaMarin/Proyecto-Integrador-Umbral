package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.model.Dificultad
import com.umbral.umbral_backend.model.Pregunta
import com.umbral.umbral_backend.repository.PreguntaRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.`when`

class BancoPreguntasServiceHu22Tests {
    private val repository = Mockito.mock(PreguntaRepository::class.java)
    private val service = BancoPreguntasService(repository)

    /** Consulta las preguntas del docente cuando no hay filtros opcionales. */
    @Test
    fun `sin filtros consulta todas las preguntas del docente`() {
        val preguntas = listOf(pregunta())
        `when`(repository.findByDocenteId(3L)).thenReturn(preguntas)

        assertEquals(preguntas, service.obtenerPreguntas(3L, null, null))
        Mockito.verify(repository).findByDocenteId(3L)
        Mockito.verifyNoMoreInteractions(repository)
    }

    /** Filtra por tema manteniendo el identificador del docente. */
    @Test
    fun `filtra por tema dentro del docente`() {
        val preguntas = listOf(pregunta())
        `when`(repository.findByDocenteIdAndTemaIgnoreCase(3L, "Algebra")).thenReturn(preguntas)

        assertEquals(preguntas, service.obtenerPreguntas(3L, "Algebra", null))
        Mockito.verify(repository).findByDocenteIdAndTemaIgnoreCase(3L, "Algebra")
        Mockito.verifyNoMoreInteractions(repository)
    }

    /** Filtra por dificultad manteniendo el identificador del docente. */
    @Test
    fun `filtra por dificultad dentro del docente`() {
        val preguntas = listOf(pregunta())
        `when`(repository.findByDocenteIdAndDificultad(3L, Dificultad.FACIL)).thenReturn(preguntas)

        assertEquals(preguntas, service.obtenerPreguntas(3L, null, Dificultad.FACIL))
        Mockito.verify(repository).findByDocenteIdAndDificultad(3L, Dificultad.FACIL)
        Mockito.verifyNoMoreInteractions(repository)
    }

    /** Combina tema y dificultad sin perder el filtro docente. */
    @Test
    fun `combina tema y dificultad manteniendo el docente`() {
        val preguntas = listOf(pregunta())
        `when`(repository.findByDocenteIdAndTemaIgnoreCaseAndDificultad(3L, "Algebra", Dificultad.FACIL))
            .thenReturn(preguntas)

        assertEquals(preguntas, service.obtenerPreguntas(3L, "Algebra", Dificultad.FACIL))
        Mockito.verify(repository).findByDocenteIdAndTemaIgnoreCaseAndDificultad(3L, "Algebra", Dificultad.FACIL)
        Mockito.verifyNoMoreInteractions(repository)
    }

    private fun pregunta() = Pregunta(
        enunciado = "Test question",
        tema = "Algebra",
        dificultad = Dificultad.FACIL,
        opciones = listOf("A", "B"),
        respuestaCorrecta = "A",
        docenteId = 3L
    )
}
