package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*

data class HijoMovil(val id: Long, val nombre: String, val seccion: String)
data class PuntajeHijo(val nombre: String, val fecha: String, val puntaje: Double)

@RestController
class FamiliaMovilController(private val identidad: IdentidadAcademica, private val jdbc: JdbcTemplate) {
    @GetMapping("/api/apoderado/hijos")
    fun hijos(@AuthenticationPrincipal jwt: Jwt): List<HijoMovil> {
        val actor = identidad.actor(jwt, "APODERADO")
        return identidad.consulta {
            jdbc.query("""
                SELECT p.id, COALESCE(NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), ''), u.email) AS nombre,
                       (SELECT MIN(s.nombre) FROM adm_matricula m JOIN adm_seccion s ON s.id = m.seccion_id
                        WHERE m.alumno_id = p.id AND m.activa = true AND s.activa = true) AS seccion
                FROM adm_apoderado a JOIN adm_apoderado_hijos h ON h.apoderado_id = a.id
                JOIN adm_perfil p ON p.id = h.perfil_id AND p.rol = 'ALUMNO'
                JOIN auth_user u ON u.id = p.user_id AND u.is_active = true
                WHERE a.perfil_id = ? ORDER BY nombre, p.id
            """.trimIndent(), { rs, _ -> HijoMovil(rs.getLong("id"), rs.getString("nombre"),
                rs.getString("seccion") ?: "") }, actor.id)
        }
    }

    @GetMapping("/api/apoderado/hijos/{alumnoId}/resultados")
    fun resultados(@AuthenticationPrincipal jwt: Jwt, @PathVariable alumnoId: Long): List<PuntajeHijo> {
        identidad.exigirHijo(identidad.actor(jwt, "APODERADO").id, alumnoId)
        return identidad.consulta {
            jdbc.query("""
                SELECT s.nombre, s.fecha, r.puntaje FROM adm_resultado r
                JOIN adm_simulacro s ON s.id = r.simulacro_id AND s.activa = true
                JOIN adm_matricula m ON m.id = r.matricula_id
                WHERE m.alumno_id = ? ORDER BY s.fecha, s.id
            """.trimIndent(), { rs, _ -> PuntajeHijo(rs.getString("nombre"),
                rs.getDate("fecha").toLocalDate().toString(), rs.getDouble("puntaje")) }, alumnoId)
        }
    }
}
