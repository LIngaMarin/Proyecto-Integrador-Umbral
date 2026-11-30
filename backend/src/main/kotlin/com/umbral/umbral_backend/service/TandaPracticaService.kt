package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.dto.PreguntaPracticaDTO
import com.umbral.umbral_backend.model.Dificultad
import com.umbral.umbral_backend.repository.PreguntaRepository
import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

data class CursoPractica(val id: Long, val nombre: String)
data class ErrorTanda(val preguntaId: Long, val enunciado: String, val respuesta: String)
data class RevisionTanda(val preguntaId: Long, val enunciado: String, val respuesta: String, val correcta: Boolean)
data class EstadoTanda(
    val id: Long, val curso: String, val dificultad: String, val respondidas: Int,
    val pregunta: PreguntaPracticaDTO?, val correctas: Int?, val errores: List<ErrorTanda>,
    val revision: List<RevisionTanda> = emptyList()
)

@Service
class TandaPracticaService(
    private val jdbc: JdbcTemplate,
    private val identidad: IdentidadAcademica,
    private val preguntas: PreguntaRepository,
    private val respuestas: RespuestaPracticaService
) {
    private data class Tanda(val id: Long, val curso: String, val dificultad: String)
    private data class Item(val preguntaId: Long, val enunciado: String, val respuesta: String?, val correcta: Boolean)

    fun cursos(alumno: Actor): List<CursoPractica> = identidad.consulta {
        jdbc.query("""
            SELECT DISTINCT c.id, c.nombre FROM adm_matricula m
            JOIN adm_seccion s ON s.id = m.seccion_id AND s.activa = true
            JOIN adm_curso c ON c.id = s.curso_id AND c.activo = true
            WHERE m.alumno_id = ? AND m.activa = true ORDER BY c.nombre, c.id
        """.trimIndent(), { rs, _ -> CursoPractica(rs.getLong(1), rs.getString(2)) }, alumno.id)
    }

    @Transactional(readOnly = true)
    fun actual(alumno: Actor): EstadoTanda? = buscar(alumno.id)?.let(::estado)

    @Transactional
    fun iniciar(alumno: Actor, cursoId: Long, dificultad: Dificultad): EstadoTanda {
        buscar(alumno.id)?.let { return estado(it) }
        val curso = cursos(alumno).firstOrNull { it.id == cursoId }
            ?: throw ResponseStatusException(HttpStatus.FORBIDDEN, "El curso no pertenece a tus matrículas activas.")

        // El banco actual identifica preguntas por docente. Solo considera docentes
        // asignados al curso elegido que también tienen una sección activa del alumno.
        val candidatas = identidad.consulta {
            jdbc.query("""
                SELECT q.id, q.tema, q.enunciado FROM preguntas q
                WHERE q.estado = 'APROBADA' AND q.dificultad = ?
                  AND EXISTS (SELECT 1 FROM adm_matricula m
                      JOIN adm_seccion s ON s.id = m.seccion_id AND s.activa = true
                      JOIN adm_horario h ON h.seccion_id = s.id AND h.activa = true
                      JOIN adm_perfil p ON p.id = h.docente_id AND p.rol = 'DOCENTE'
                      JOIN auth_user u ON u.id = p.user_id AND u.is_active = true
                      WHERE m.alumno_id = ? AND m.activa = true AND s.curso_id = ? AND p.id = q.docente_id
                      AND NOT (u.email = 'patricia.huaman@demo.umbral.pe'
                        AND q.tema IN ('Comunicación', 'Comunicacion demo')
                        AND q.enunciado LIKE 'Completa con el verbo «%'))
                  AND EXISTS (SELECT 1 FROM pregunta_opciones o WHERE o.pregunta_id = q.id)
                  AND NOT EXISTS (SELECT 1 FROM respuestas_practica r
                      WHERE r.alumno_id = ? AND r.pregunta_id = q.id)
                ORDER BY q.id
            """.trimIndent(), { rs, _ ->
                val enunciado = rs.getString("enunciado")
                val habilidad = if (rs.getString("tema") == "Comunicación" && "\n\n" in enunciado)
                    enunciado.substringBefore("\n\n") else rs.getString("tema")
                rs.getLong("id") to habilidad
            }, dificultad.name, alumno.id, cursoId, alumno.id)
        }
        if (candidatas.size < TOTAL) throw ResponseStatusException(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "Hay ${candidatas.size} preguntas nuevas de este nivel. Necesitas 10 para comenzar."
        )
        jdbc.update("""
            INSERT INTO tandas_practica (alumno_id, alumno_activo, curso_id, curso_nombre, dificultad)
            VALUES (?, ?, ?, ?, ?)
        """.trimIndent(), alumno.id, alumno.id, curso.id, curso.nombre, dificultad.name)
        val tanda = checkNotNull(buscar(alumno.id))
        // Alterna habilidades cuando el banco ofrece varias, sin repetir preguntas respondidas.
        val grupos = candidatas.shuffled().groupBy({ it.second }, { it.first }).values
        val seleccion = (0 until TOTAL).asSequence()
            .flatMap { posicion -> grupos.asSequence().mapNotNull { it.getOrNull(posicion) } }
            .take(TOTAL)
        seleccion.forEachIndexed { i, id ->
            jdbc.update("INSERT INTO tanda_preguntas (tanda_id, posicion, pregunta_id) VALUES (?, ?, ?)", tanda.id, i + 1, id)
        }
        return estado(tanda)
    }

    /** Libera el cupo de práctica, conservando las respuestas y la tanda para el historial. */
    @Transactional
    fun cerrar(alumno: Actor, tandaId: Long) {
        jdbc.update("""
            UPDATE tandas_practica SET alumno_activo = NULL
            WHERE id = ? AND alumno_id = ? AND alumno_activo = ?
        """.trimIndent(), tandaId, alumno.id, alumno.id)
    }

    @Transactional
    fun responder(alumno: Actor, tandaId: Long, preguntaId: Long, respuesta: String): EstadoTanda {
        // Bloquea la tanda mientras se valida el orden y se enlaza la evaluación persistida.
        val tanda = jdbc.query("""
            SELECT id, curso_nombre, dificultad FROM tandas_practica
            WHERE id = ? AND alumno_id = ? AND (alumno_activo = ? OR fecha_fin IS NOT NULL) FOR UPDATE
        """.trimIndent(), { rs, _ -> Tanda(rs.getLong(1), rs.getString(2), rs.getString(3)) }, tandaId, alumno.id, alumno.id)
            .singleOrNull() ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Práctica no disponible.")
        val items = items(tanda)
        if (items.any { it.preguntaId == preguntaId && it.respuesta != null }) return estado(tanda, items)
        val siguiente = items.indexOfFirst { it.respuesta == null }
        if (siguiente < 0 || items[siguiente].preguntaId != preguntaId)
            throw ResponseStatusException(HttpStatus.CONFLICT, "Responde primero la pregunta actual.")
        val intento = respuestas.registrar(alumno, preguntaId, respuesta)
        jdbc.update("UPDATE tanda_preguntas SET respuesta_id = ? WHERE tanda_id = ? AND posicion = ?", intento.id, tanda.id, siguiente + 1)
        if (siguiente == TOTAL - 1)
            jdbc.update("UPDATE tandas_practica SET alumno_activo = NULL, fecha_fin = CURRENT_TIMESTAMP WHERE id = ?", tanda.id)
        return estado(tanda)
    }

    private fun buscar(alumnoId: Long): Tanda? = jdbc.query("""
        SELECT id, curso_nombre, dificultad FROM tandas_practica WHERE alumno_activo = ?
    """.trimIndent(), { rs, _ -> Tanda(rs.getLong(1), rs.getString(2), rs.getString(3)) }, alumnoId).singleOrNull()

    private fun items(tanda: Tanda): List<Item> = jdbc.query("""
        SELECT p.id, p.enunciado, r.respuesta, r.correcta FROM tanda_preguntas tp
        JOIN preguntas p ON p.id = tp.pregunta_id
        LEFT JOIN respuestas_practica r ON r.id = tp.respuesta_id
        WHERE tp.tanda_id = ? ORDER BY tp.posicion
    """.trimIndent(), { rs, _ -> Item(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4)) }, tanda.id)

    private fun estado(tanda: Tanda, items: List<Item> = items(tanda)): EstadoTanda {
        val pendiente = items.firstOrNull { it.respuesta == null }
        val pregunta = pendiente?.let { preguntas.findById(it.preguntaId).orElseThrow() }?.let {
            PreguntaPracticaDTO(it.id, it.enunciado, it.tema, it.dificultad, it.opciones.toList())
        }
        return EstadoTanda(
            tanda.id, tanda.curso, tanda.dificultad, items.count { it.respuesta != null },
            pregunta, if (pendiente == null) items.count { it.correcta } else null,
            if (pendiente == null) items.filterNot { it.correcta }.map { ErrorTanda(it.preguntaId, it.enunciado, checkNotNull(it.respuesta)) }
            else emptyList(),
            if (pendiente == null) items.map {
                RevisionTanda(it.preguntaId, it.enunciado, checkNotNull(it.respuesta), it.correcta)
            } else emptyList()
        )
    }

    private companion object { const val TOTAL = 10 }
}
