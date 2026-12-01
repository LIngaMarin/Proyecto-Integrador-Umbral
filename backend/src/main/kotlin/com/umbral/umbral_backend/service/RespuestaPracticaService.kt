package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.model.*
import com.umbral.umbral_backend.repository.*
import com.umbral.umbral_backend.security.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import org.springframework.http.HttpStatus

@Service
class RespuestaPracticaService(
    private val preguntas: PreguntaRepository,
    private val respuestas: RespuestaPracticaRepository,
    private val identidad: IdentidadAcademica
) {
    @Transactional(readOnly = true)
    fun resumenHijo(apoderado: Actor, alumnoId: Long): Map<String, Int> {
        identidad.exigirHijo(apoderado.id, alumnoId)
        val intentos = intentosOficiales(alumnoId)
        return mapOf("intentos" to intentos.size, "aciertos" to intentos.count { it.correcta })
    }

    private fun intentosOficiales(alumnoId: Long) =
        respuestas.findByAlumnoIdOrderByFechaDescIdDesc(alumnoId)
            .sortedBy { it.id }.distinctBy { it.preguntaId }

    /** Recupera respuestas propias persistidas, sin incluir soluciones ni registros de otros alumnos. */
    @Transactional(readOnly=true)
    fun historial(alumno: Actor): List<Map<String,Any>> {
        // Conserva la primera respuesta como calificación oficial, incluso en bases con reenvíos antiguos.
        val intentos = intentosOficiales(alumno.id)
            .sortedWith(compareByDescending<RespuestaPractica> { it.fecha }.thenByDescending { it.id })
        val banco=preguntas.findAllById(intentos.map{it.preguntaId}.distinct()).associateBy{it.id}
        return intentos.map{r -> mapOf("id" to r.id,"preguntaId" to r.preguntaId,
            "enunciado" to banco.getValue(r.preguntaId).enunciado,"tema" to banco.getValue(r.preguntaId).tema,
            "respuesta" to r.respuesta,"correcta" to r.correcta,"fecha" to r.fecha)}
    }

    /** Valida el acceso a una pregunta aprobada y guarda la respuesta del alumno con su evaluación. */
    @Transactional
    fun registrar(alumno: Actor, preguntaId: Long, respuesta: String): RespuestaPractica =
        guardar(alumno, preguntaId, respuesta, conservarPrimerIntento = true)

    @Transactional
    fun registrarEnTanda(alumno: Actor, preguntaId: Long, respuesta: String): RespuestaPractica =
        guardar(alumno, preguntaId, respuesta, conservarPrimerIntento = false)

    private fun guardar(alumno: Actor, preguntaId: Long, respuesta: String, conservarPrimerIntento: Boolean): RespuestaPractica {
        if (respuesta.isBlank() || respuesta.length > 255 || preguntaId <= 0)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Respuesta o pregunta inválida")
        // Usa el mismo mensaje si la pregunta no existe o todavía no está publicada.
        val pregunta = preguntas.findOneById(preguntaId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "La pregunta no está disponible")
        if (pregunta.estado != EstadoPregunta.APROBADA) throw ResponseStatusException(HttpStatus.NOT_FOUND, "La pregunta no está disponible")
        identidad.exigirPregunta(alumno.id, pregunta.docenteId)
        if (respuesta !in pregunta.opciones) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Seleccione una opción válida")
        // El bloqueo de la pregunta serializa los envíos concurrentes. Un reenvío
        // recibe la evaluación original y no modifica la nota ni crea otro intento.
        if (conservarPrimerIntento) {
            respuestas.findFirstByAlumnoIdAndPreguntaIdOrderByIdAsc(alumno.id, pregunta.id)?.let { return it }
        }
        return respuestas.save(RespuestaPractica(preguntaId = pregunta.id, alumnoId = alumno.id,
            respuesta = respuesta, correcta = respuesta == pregunta.respuestaCorrecta))
    }
}
