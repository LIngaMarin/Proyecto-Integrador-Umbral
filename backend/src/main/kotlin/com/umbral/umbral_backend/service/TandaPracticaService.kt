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
import java.sql.ResultSet
import java.time.Duration
import java.time.LocalDateTime
import kotlin.random.Random

data class SeccionPractica(val nombre: String, val docentes: List<String>)
data class CursoPractica(val id: Long, val nombre: String, val secciones: List<SeccionPractica>)
private data class FilaCurso(val id: Long, val nombre: String, val seccionId: Long, val seccion: String, val docente: String?)
data class RondaHistorial(val id: Long, val curso: String, val dificultad: String, val fecha: LocalDateTime,
    val correctas: Int, val total: Int)
data class ErrorTanda(val preguntaId: Long, val enunciado: String, val respuesta: String)
data class RevisionTanda(
    val preguntaId: Long, val enunciado: String, val respuesta: String, val correcta: Boolean,
    val respuestaCorrecta: String, val explicacion: String?
)
data class EstadoTanda(
    val id: Long, val curso: String, val dificultad: String, val respondidas: Int,
    val pregunta: PreguntaPracticaDTO?, val correctas: Int?, val errores: List<ErrorTanda>,
    val revision: List<RevisionTanda> = emptyList(),
    val segundosTranscurridos: Long = 0
)

@Service
class TandaPracticaService(
    private val jdbc: JdbcTemplate,
    private val identidad: IdentidadAcademica,
    private val preguntas: PreguntaRepository,
    private val respuestas: RespuestaPracticaService
) {
    private data class Tanda(val id: Long, val curso: String, val dificultad: String, val segundos: Long)
    private data class Item(
        val preguntaId: Long, val enunciado: String, val respuesta: String?, val correcta: Boolean,
        val respuestaCorrecta: String, val explicacion: String?
    )
    private data class Candidata(val id: Long, val habilidad: String, val intentos: Long)

    fun cursos(alumnoId: Long): List<CursoPractica> = identidad.consulta {
        jdbc.query("""
            SELECT DISTINCT c.id, c.nombre, s.id AS seccion_id, s.nombre AS seccion,
                CASE WHEN u.id IS NOT NULL
                    THEN COALESCE(NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), ''), u.email)
                END AS docente
            FROM adm_matricula m
            JOIN adm_seccion s ON s.id = m.seccion_id AND s.activa = true
            JOIN adm_curso c ON c.id = s.curso_id AND c.activo = true
            LEFT JOIN adm_horario h ON h.seccion_id = s.id AND h.activa = true
            LEFT JOIN adm_perfil p ON p.id = h.docente_id AND p.rol = 'DOCENTE'
            LEFT JOIN auth_user u ON u.id = p.user_id AND u.is_active = true
            WHERE m.alumno_id = ? AND m.activa = true ORDER BY c.nombre, c.id, s.nombre, s.id, docente
        """.trimIndent(), { rs, _ -> FilaCurso(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4), rs.getString(5)) },
            alumnoId).groupBy { it.id }.values.map { filas ->
            val curso = filas.first()
            val secciones = filas.groupBy { it.seccionId }.values.map {
                SeccionPractica(it.first().seccion, it.mapNotNull(FilaCurso::docente).distinct())
            }
            CursoPractica(curso.id, curso.nombre, secciones)
        }
    }

    @Transactional(readOnly = true)
    fun actual(alumno: Actor): EstadoTanda? = buscar(alumno.id)?.let(::estado)

    @Transactional(readOnly = true)
    fun historial(alumno: Actor): List<RondaHistorial> = jdbc.query("""
        SELECT t.id, t.curso_nombre, t.dificultad, t.fecha_fin,
            SUM(CASE WHEN r.correcta THEN 1 ELSE 0 END) AS correctas, COUNT(r.id) AS total
        FROM tandas_practica t
        JOIN tanda_preguntas tp ON tp.tanda_id = t.id
        JOIN respuestas_practica r ON r.id = tp.respuesta_id
        WHERE t.alumno_id = ? AND t.fecha_fin IS NOT NULL
        GROUP BY t.id, t.curso_nombre, t.dificultad, t.fecha_fin
        ORDER BY t.fecha_fin DESC, t.id DESC
    """.trimIndent(), { rs, _ ->
        RondaHistorial(rs.getLong("id"), rs.getString("curso_nombre"), rs.getString("dificultad"),
            rs.getTimestamp("fecha_fin").toLocalDateTime(), rs.getInt("correctas"), rs.getInt("total"))
    }, alumno.id)

    @Transactional(readOnly = true)
    fun ultimoResultado(alumno: Actor): EstadoTanda? = jdbc.query("""
        SELECT id, curso_nombre, dificultad, fecha_inicio, fecha_fin AS hasta FROM tandas_practica
        WHERE alumno_id = ? AND fecha_fin IS NOT NULL ORDER BY fecha_fin DESC, id DESC LIMIT 1
    """.trimIndent(), { rs, _ -> leerTanda(rs) }, alumno.id).singleOrNull()?.let(::estado)

    @Transactional(readOnly = true)
    fun resultado(alumno: Actor, id: Long): EstadoTanda {
        val tanda = jdbc.query("""
            SELECT id, curso_nombre, dificultad, fecha_inicio, fecha_fin AS hasta FROM tandas_practica
            WHERE id = ? AND alumno_id = ? AND fecha_fin IS NOT NULL
        """.trimIndent(), { rs, _ -> leerTanda(rs) }, id, alumno.id).singleOrNull()
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "La práctica completada no está disponible.")
        return estado(tanda)
    }

    @Transactional
    fun iniciar(alumno: Actor, cursoId: Long, dificultad: Dificultad): EstadoTanda {
        jdbc.queryForObject("SELECT id FROM adm_perfil WHERE id = ? FOR UPDATE", Long::class.java, alumno.id)
        buscar(alumno.id)?.let { return estado(it) }
        val curso = cursos(alumno.id).firstOrNull { it.id == cursoId }
            ?: throw ResponseStatusException(HttpStatus.FORBIDDEN, "El curso no pertenece a tus matrículas activas.")
        val anteriores = jdbc.queryForList("""
            SELECT pregunta_id FROM tanda_preguntas WHERE tanda_id = (
                SELECT MAX(id) FROM tandas_practica WHERE alumno_id = ? AND curso_id = ? AND dificultad = ?
            )
        """.trimIndent(), Long::class.java, alumno.id, cursoId, dificultad.name).toSet()

        // El banco actual identifica preguntas por docente. Solo considera docentes
        // asignados al curso elegido que también tienen una sección activa del alumno.
        val candidatas = identidad.consulta {
            jdbc.query("""
                SELECT q.id, q.tema, q.enunciado,
                    (SELECT COUNT(*) FROM respuestas_practica r WHERE r.alumno_id = ? AND r.pregunta_id = q.id) AS intentos
                FROM preguntas q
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
                ORDER BY q.id
            """.trimIndent(), { rs, _ ->
                val enunciado = rs.getString("enunciado")
                val tema = rs.getString("tema")
                val pregunta = enunciado.substringAfterLast("\n\n").replace(Regex("\\d+(?:[.,]\\d+)?"), "#")
                val habilidad = if ("\n\n" in enunciado) "$tema: $pregunta" else "$tema: ${pregunta.take(85)}"
                Candidata(rs.getLong("id"), habilidad, rs.getLong("intentos"))
            }, alumno.id, dificultad.name, alumno.id, cursoId)
        }
        if (candidatas.size < TOTAL) throw ResponseStatusException(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "Este curso tiene ${candidatas.size} preguntas publicadas de este nivel. Se necesitan 10 para iniciar una ronda."
        )
        jdbc.update("""
            INSERT INTO tandas_practica (alumno_id, alumno_activo, curso_id, curso_nombre, dificultad)
            VALUES (?, ?, ?, ?, ?)
        """.trimIndent(), alumno.id, alumno.id, curso.id, curso.nombre, dificultad.name)
        val tanda = checkNotNull(buscar(alumno.id))
        // Prioriza preguntas menos practicadas. En cada bloque alterna habilidades antes de repetir un tema.
        val (diferentes, deRepaso) = candidatas.shuffled().partition { it.id !in anteriores }
        val seleccion = (alternarTipos(diferentes) + alternarTipos(deRepaso)).take(TOTAL)
        seleccion.toList().shuffled().forEachIndexed { i, candidata ->
            jdbc.update("INSERT INTO tanda_preguntas (tanda_id, posicion, pregunta_id) VALUES (?, ?, ?)", tanda.id, i + 1, candidata.id)
        }
        return estado(tanda)
    }

    private fun alternarTipos(candidatas: List<Candidata>): Sequence<Candidata> {
        val habilidades = candidatas.groupBy { it.habilidad }.values.map { grupo -> grupo.sortedBy { it.intentos } }
        return (0 until TOTAL).asSequence().flatMap { i ->
            habilidades.mapNotNull { it.getOrNull(i) }.sortedBy { it.intentos }
        }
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
            SELECT id, curso_nombre, dificultad, fecha_inicio, COALESCE(fecha_fin, CURRENT_TIMESTAMP) AS hasta
            FROM tandas_practica
            WHERE id = ? AND alumno_id = ? AND (alumno_activo = ? OR fecha_fin IS NOT NULL) FOR UPDATE
        """.trimIndent(), { rs, _ -> leerTanda(rs) }, tandaId, alumno.id, alumno.id)
            .singleOrNull() ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Práctica no disponible.")
        val items = items(tanda)
        if (items.any { it.preguntaId == preguntaId && it.respuesta != null }) return estado(tanda, items)
        val siguiente = items.indexOfFirst { it.respuesta == null }
        if (siguiente < 0 || items[siguiente].preguntaId != preguntaId)
            throw ResponseStatusException(HttpStatus.CONFLICT, "Responde primero la pregunta actual.")
        val intento = respuestas.registrarEnTanda(alumno, preguntaId, respuesta)
        jdbc.update("UPDATE tanda_preguntas SET respuesta_id = ? WHERE tanda_id = ? AND posicion = ?", intento.id, tanda.id, siguiente + 1)
        if (siguiente == TOTAL - 1)
            jdbc.update("UPDATE tandas_practica SET alumno_activo = NULL, fecha_fin = CURRENT_TIMESTAMP WHERE id = ?", tanda.id)
        return estado(tanda)
    }

    private fun buscar(alumnoId: Long): Tanda? = jdbc.query("""
        SELECT id, curso_nombre, dificultad, fecha_inicio, CURRENT_TIMESTAMP AS hasta
        FROM tandas_practica WHERE alumno_activo = ?
    """.trimIndent(), { rs, _ -> leerTanda(rs) }, alumnoId).singleOrNull()

    private fun leerTanda(rs: ResultSet): Tanda {
        val inicio = rs.getTimestamp("fecha_inicio").toLocalDateTime()
        val hasta = rs.getTimestamp("hasta").toLocalDateTime()
        return Tanda(rs.getLong("id"), rs.getString("curso_nombre"), rs.getString("dificultad"),
            Duration.between(inicio, hasta).seconds.coerceAtLeast(0))
    }

    private fun items(tanda: Tanda): List<Item> = jdbc.query("""
        SELECT p.id, p.enunciado, r.respuesta, r.correcta, p.respuesta_correcta,
            s.paso_a_paso, s.explicacion_errores_comunes
        FROM tanda_preguntas tp
        JOIN preguntas p ON p.id = tp.pregunta_id
        LEFT JOIN respuestas_practica r ON r.id = tp.respuesta_id
        LEFT JOIN solucionarios s ON s.pregunta_id = p.id AND s.estado = 'APROBADO'
        WHERE tp.tanda_id = ? ORDER BY tp.posicion
    """.trimIndent(), { rs, _ ->
        Item(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4),
            rs.getString(5).orEmpty(),
            listOfNotNull(rs.getString(6), rs.getString(7)).joinToString("\n").ifBlank { null })
    }, tanda.id)

    private fun estado(tanda: Tanda, items: List<Item> = items(tanda)): EstadoTanda {
        val pendiente = items.firstOrNull { it.respuesta == null }
        val pregunta = pendiente?.let { preguntas.findById(it.preguntaId).orElseThrow() }?.let {
            PreguntaPracticaDTO(it.id, it.enunciado, it.tema, it.dificultad,
                it.opciones.sorted().shuffled(Random(tanda.id xor it.id)))
        }
        return EstadoTanda(
            tanda.id, tanda.curso, tanda.dificultad, items.count { it.respuesta != null },
            pregunta, if (pendiente == null) items.count { it.correcta } else null,
            if (pendiente == null) items.filterNot { it.correcta }.map { ErrorTanda(it.preguntaId, it.enunciado, checkNotNull(it.respuesta)) }
            else emptyList(),
            if (pendiente == null) items.map {
                RevisionTanda(it.preguntaId, it.enunciado, checkNotNull(it.respuesta), it.correcta,
                    it.respuestaCorrecta, it.explicacion)
            } else emptyList(),
            tanda.segundos
        )
    }

    private companion object { const val TOTAL = 10 }
}
