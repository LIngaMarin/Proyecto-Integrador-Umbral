package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.model.EstadoSolucionario
import com.umbral.umbral_backend.repository.PreguntaRepository
import com.umbral.umbral_backend.repository.SolucionarioRepository
import com.umbral.umbral_backend.service.ia.AsistenteIA
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

/** Una respuesta incorrecta y cuántos alumnos la eligieron. */
data class ErrorFrecuente(val respuesta: String, val cantidad: Int, val porcentaje: Int)

/** HU 29: errores más comunes de una pregunta y su explicación. */
data class ErroresComunesDTO(
    val preguntaId: Long,
    val intentos: Int,
    val incorrectas: Int,
    val errores: List<ErrorFrecuente>,
    val explicacion: String,
    val generadoPorIA: Boolean
)

/**
 * HU 29: cuenta las respuestas incorrectas más frecuentes (solo el primer intento de cada alumno)
 * y pide a Gemini una explicación. Sin clave, arma una explicación básica con los datos.
 * Si la pregunta tiene un solucionario en borrador, guarda ahí la explicación para revisarla (HU 30).
 */
@Service
class ErroresComunesService(
    private val jdbc: JdbcTemplate,
    private val preguntas: PreguntaRepository,
    private val solucionarios: SolucionarioRepository,
    private val ia: AsistenteIA
) {
    @Transactional
    fun explicar(preguntaId: Long): ErroresComunesDTO {
        val pregunta = preguntas.findById(preguntaId).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND, "Pregunta no encontrada")
        }
        // Primer intento de cada alumno: los reintentos no inflan los errores.
        val primeros = jdbc.query("""
            SELECT r.respuesta, r.correcta FROM respuestas_practica r
            WHERE r.pregunta_id = ? AND r.id = (SELECT MIN(p.id) FROM respuestas_practica p
                WHERE p.pregunta_id = r.pregunta_id AND p.alumno_id = r.alumno_id)
        """.trimIndent(), { rs, _ -> rs.getString("respuesta") to rs.getBoolean("correcta") }, preguntaId)
        val incorrectas = primeros.filter { !it.second }
        val errores = incorrectas.groupingBy { it.first.trim() }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { ErrorFrecuente(it.key, it.value, if (primeros.isEmpty()) 0 else it.value * 100 / primeros.size) }

        if (errores.isEmpty()) {
            return ErroresComunesDTO(preguntaId, primeros.size, 0, emptyList(),
                if (primeros.isEmpty()) "Todavía nadie respondió esta pregunta."
                else "Todos los alumnos respondieron bien en su primer intento.", false)
        }

        val prompt = """
            Eres docente de una academia preuniversitaria del Perú. Explica en un párrafo breve por qué
            los alumnos eligen cada respuesta incorrecta y cómo anticipar esa duda en clase.
            Pregunta: ${pregunta.enunciado}
            Respuesta correcta: ${pregunta.respuestaCorrecta}
            Respuestas incorrectas más frecuentes:
            ${errores.joinToString("\n") { "- \"${it.respuesta}\": ${it.cantidad} alumnos (${it.porcentaje}%)" }}
        """.trimIndent()
        val conIA = ia.generar(prompt)?.take(4000)
        val explicacion = conIA ?: explicacionBasica(pregunta.respuestaCorrecta, errores, primeros.size)

        solucionarios.findByPregunta_Id(preguntaId)?.takeIf { it.estado == EstadoSolucionario.BORRADOR }?.let {
            it.explicacionErroresComunes = explicacion
            solucionarios.save(it)
        }
        return ErroresComunesDTO(preguntaId, primeros.size, incorrectas.size, errores, explicacion, conIA != null)
    }

    /** Respaldo sin IA: resume los datos reales de las respuestas. */
    private fun explicacionBasica(correcta: String, errores: List<ErrorFrecuente>, intentos: Int): String {
        val principal = errores.first()
        return "De $intentos primeros intentos, el error más frecuente fue \"${principal.respuesta}\" " +
            "(${principal.cantidad} alumnos, ${principal.porcentaje}%). La respuesta correcta es \"$correcta\". " +
            "Conviene repasar en clase el paso que lleva a \"${principal.respuesta}\" y comparar ese resultado con la solución."
    }
}
