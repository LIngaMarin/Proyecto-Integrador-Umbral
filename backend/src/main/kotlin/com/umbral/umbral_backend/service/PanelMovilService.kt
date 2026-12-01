package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class ClaseMovil(
    val id: Long, val curso: String, val seccion: String, val aula: String,
    val sede: String, val dia: Int, val horaInicio: String, val horaFin: String, val docente: String
)

data class ProgresoMovil(val curso: String, val completadas: Int, val totales: Int)
data class TemaMovil(val tema: String, val aciertoPct: Int)

@Service
class PanelMovilService(private val jdbc: JdbcTemplate, private val identidad: IdentidadAcademica) {
    private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")

    // Django numera los días desde cero; el cliente Android usa el índice ISO desde uno.
    fun horario(actor: Actor): List<ClaseMovil> = horario(actor.id, docente = actor.rol == "DOCENTE")

    fun horarioAlumno(alumnoId: Long): List<ClaseMovil> = horario(alumnoId, docente = false)

    private fun horario(perfilId: Long, docente: Boolean): List<ClaseMovil> = identidad.consulta {
        val acceso = if (docente) "h.docente_id = ?" else """
            EXISTS (SELECT 1 FROM adm_matricula m
                    WHERE m.seccion_id = s.id AND m.alumno_id = ? AND m.activa = true)
        """
        jdbc.query("""
            SELECT h.id, c.nombre AS curso, s.nombre AS seccion, a.nombre AS aula, sd.nombre AS sede,
                   h.dia_semana, h.hora_inicio, h.hora_fin, u.first_name, u.last_name, u.email, u.username
            FROM adm_horario h
            JOIN adm_seccion s ON s.id = h.seccion_id AND s.activa = true
            JOIN adm_curso c ON c.id = s.curso_id AND c.activo = true
            JOIN adm_aula a ON a.id = h.aula_id AND a.activa = true
            JOIN adm_sede sd ON sd.id = a.sede_id AND sd.activa = true
            JOIN adm_perfil p ON p.id = h.docente_id AND p.rol = 'DOCENTE'
            JOIN auth_user u ON u.id = p.user_id AND u.is_active = true
            WHERE h.activa = true AND $acceso
            ORDER BY h.dia_semana, h.hora_inicio, h.id
        """.trimIndent(), { rs, _ ->
            val docente = listOf(rs.getString("first_name"), rs.getString("last_name"))
                .filterNotNull().joinToString(" ").trim().ifBlank { rs.getString("email").orEmpty() }
                .ifBlank { rs.getString("username").orEmpty() }
            ClaseMovil(
                rs.getLong("id"), rs.getString("curso"), rs.getString("seccion"),
                rs.getString("aula"), rs.getString("sede"), rs.getInt("dia_semana") + 1,
                rs.getObject("hora_inicio", LocalTime::class.java).format(formatoHora),
                rs.getObject("hora_fin", LocalTime::class.java).format(formatoHora), docente
            )
        }, perfilId)
    }

    // El banco asigna preguntas al docente. Se cuentan una vez por curso aunque existan
    // varios horarios o intentos. Una pregunta completada tiene al menos un intento propio.
    fun progreso(alumnoId: Long): List<ProgresoMovil> = identidad.consulta {
        jdbc.query("""
            SELECT c.nombre, COUNT(DISTINCT r.pregunta_id) AS completadas,
                   COUNT(DISTINCT q.id) AS totales
            FROM adm_matricula m
            JOIN adm_seccion s ON s.id = m.seccion_id AND s.activa = true
            JOIN adm_curso c ON c.id = s.curso_id AND c.activo = true
            LEFT JOIN adm_horario h ON h.seccion_id = s.id AND h.activa = true
            LEFT JOIN adm_perfil p ON p.id = h.docente_id AND p.rol = 'DOCENTE'
            LEFT JOIN auth_user u ON u.id = p.user_id AND u.is_active = true
            LEFT JOIN preguntas q ON q.docente_id = p.id AND u.id IS NOT NULL AND q.estado = 'APROBADA'
            LEFT JOIN respuestas_practica r ON r.pregunta_id = q.id AND r.alumno_id = m.alumno_id
            WHERE m.alumno_id = ? AND m.activa = true
            GROUP BY c.id, c.nombre
            ORDER BY c.nombre, c.id
        """.trimIndent(), { rs, _ ->
            ProgresoMovil(rs.getString("nombre"), rs.getInt("completadas"), rs.getInt("totales"))
        }, alumnoId)
    }

    // El porcentaje parte de intentos ya evaluados y guardados por Spring Boot.
    fun temasDebiles(alumnoId: Long): List<TemaMovil> = identidad.consulta {
        jdbc.query("""
            SELECT q.tema, SUM(CASE WHEN r.correcta THEN 1 ELSE 0 END) AS aciertos, COUNT(*) AS intentos
            FROM respuestas_practica r JOIN preguntas q ON q.id = r.pregunta_id
            WHERE r.alumno_id = ?
              AND r.id = (SELECT MIN(primera.id) FROM respuestas_practica primera
                          WHERE primera.alumno_id = r.alumno_id AND primera.pregunta_id = r.pregunta_id)
            GROUP BY q.tema
            ORDER BY AVG(CASE WHEN r.correcta THEN 1.0 ELSE 0.0 END), q.tema
        """.trimIndent(), { rs, _ ->
            TemaMovil(rs.getString("tema"), (rs.getLong("aciertos") * 100 / rs.getLong("intentos")).toInt())
        }, alumnoId)
    }
}
