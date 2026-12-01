package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

data class AlumnoSeccionMovil(val id: Long, val nombre: String, val seccion: String, val asistenciaPct: Int)

@RestController
class AlumnosDocenteController(private val identidad: IdentidadAcademica, private val jdbc: JdbcTemplate) {
    @GetMapping("/api/docente/alumnos")
    fun alumnos(@AuthenticationPrincipal jwt: Jwt): List<AlumnoSeccionMovil> {
        val docente = identidad.actor(jwt, "DOCENTE")
        return identidad.consulta {
            jdbc.query("""
                SELECT p.id, COALESCE(NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), ''), u.email) AS nombre,
                    c.nombre AS curso, s.nombre AS seccion,
                    (SELECT AVG(CASE WHEN aa.estado IN ('PRESENTE', 'TARDANZA') THEN 100.0 ELSE 0.0 END)
                     FROM adm_asistencia aa WHERE aa.alumno_id = p.id) AS asistencia
                FROM adm_matricula m
                JOIN adm_seccion s ON s.id = m.seccion_id AND s.activa = true
                JOIN adm_curso c ON c.id = s.curso_id AND c.activo = true
                JOIN adm_perfil p ON p.id = m.alumno_id AND p.rol = 'ALUMNO'
                JOIN auth_user u ON u.id = p.user_id AND u.is_active = true
                WHERE m.activa = true AND EXISTS (
                    SELECT 1 FROM adm_horario h WHERE h.seccion_id = s.id AND h.activa = true AND h.docente_id = ?
                )
                ORDER BY c.nombre, s.nombre, nombre, p.id
            """.trimIndent(), { rs, _ ->
                AlumnoSeccionMovil(rs.getLong("id"), rs.getString("nombre"),
                    "${rs.getString("curso")} · ${rs.getString("seccion")}", rs.getDouble("asistencia").toInt())
            }, docente.id)
        }
    }
}
