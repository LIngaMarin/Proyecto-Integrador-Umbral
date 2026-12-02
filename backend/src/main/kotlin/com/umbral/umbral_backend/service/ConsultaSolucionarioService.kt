package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.repository.*
import com.umbral.umbral_backend.model.EstadoPregunta
import com.umbral.umbral_backend.security.*
import com.umbral.umbral_backend.service.ia.AsistenteIA
import com.umbral.umbral_backend.service.ia.SinIA
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

data class SolucionAlumnoDTO(val preguntaId: Long, val respuestaCorrecta: String,
    val pasoAPaso: String, val explicacionErroresComunes: String?)

/** HU 53: explicación guiada para el alumno; generadaPorIA indica si vino de Gemini o del solucionario. */
data class ExplicacionAlumnoDTO(val preguntaId: Long, val explicacion: String, val generadaPorIA: Boolean)

@Service
class ConsultaSolucionarioService(private val preguntas: PreguntaRepository,
    private val respuestas: RespuestaPracticaRepository, private val soluciones: SolucionarioService,
    private val identidad: IdentidadAcademica, private val ia: AsistenteIA = SinIA) {
    /** Consulta la solución aprobada después de comprobar el acceso y un intento propio del alumno. */
    @Transactional(readOnly = true)
    fun consultar(alumno: Actor, preguntaId: Long): SolucionAlumnoDTO {
        // Evita revelar si una pregunta no publicada existe en el banco docente.
        val p = preguntas.findById(preguntaId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "La pregunta no está disponible") }
        if (p.estado != EstadoPregunta.APROBADA) throw ResponseStatusException(HttpStatus.NOT_FOUND, "La pregunta no está disponible")
        identidad.exigirPregunta(alumno.id, p.docenteId)
        if (!respuestas.existsByAlumnoIdAndPreguntaId(alumno.id, p.id))
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Debe responder primero")
        val s = soluciones.aprobadoParaPregunta(p.id)
        return SolucionAlumnoDTO(p.id,p.respuestaCorrecta,s.pasoAPaso,s.explicacionErroresComunes)
    }

    /** HU 53: explica la pregunta con IA, con las mismas comprobaciones de acceso que el solucionario. */
    fun explicar(alumno: Actor, preguntaId: Long): ExplicacionAlumnoDTO {
        val p = preguntas.findById(preguntaId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "La pregunta no está disponible") }
        if (p.estado != EstadoPregunta.APROBADA) throw ResponseStatusException(HttpStatus.NOT_FOUND, "La pregunta no está disponible")
        identidad.exigirPregunta(alumno.id, p.docenteId)
        if (!respuestas.existsByAlumnoIdAndPreguntaId(alumno.id, p.id))
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Debe responder primero")
        val respaldo = runCatching { soluciones.aprobadoParaPregunta(p.id).pasoAPaso }.getOrNull()
            ?: "La respuesta correcta es ${p.respuestaCorrecta}."
        val prompt = """
            Eres un tutor amable de una academia preuniversitaria del Perú. Explica a un alumno, en
            español sencillo y en menos de 120 palabras, cómo resolver esta pregunta paso a paso.
            Termina con un consejo corto para no equivocarse. No uses formato markdown.
            Pregunta: ${p.enunciado}
            Respuesta correcta: ${p.respuestaCorrecta}
        """.trimIndent()
        val texto = ia.generar(prompt)?.take(2000)
        return ExplicacionAlumnoDTO(p.id, texto ?: respaldo, texto != null)
    }
}
