package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.security.rolesCampus
import jakarta.validation.Valid
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*

data class ContactoCampusDto(
    @field:Size(max = 30) val telefono: String,
    @field:Size(max = 250) val intereses: String
)

data class TemaCampusDto(@field:jakarta.validation.constraints.Pattern(regexp = "claro|oscuro") val tema: String)

@RestController
class CuentaController(private val identidad: IdentidadAcademica, private val jdbc: JdbcTemplate) {
    @GetMapping("/api/cuenta")
    fun cuenta(@AuthenticationPrincipal jwt: Jwt): Map<String, Any> {
        val actor = identidad.actor(jwt, *rolesCampus.toTypedArray())
        return identidad.consulta {
            val perfil = jdbc.queryForMap("""
                SELECT u.first_name AS nombres, u.last_name AS apellidos,
                       COALESCE(cc.telefono, a.telefono, '') AS telefono,
                       COALESCE(cc.intereses, '') AS intereses,
                       p.tema_campus
                FROM adm_perfil p JOIN auth_user u ON u.id = p.user_id
                LEFT JOIN contacto_campus cc ON cc.perfil_id = p.id
                LEFT JOIN adm_apoderado a ON a.perfil_id = p.id
                WHERE p.id = ?
            """.trimIndent(), actor.id).mapKeys { it.key.lowercase() }
            val secciones = when (actor.rol) {
                "DOCENTE" -> jdbc.queryForList("""
                    SELECT DISTINCT s.id, s.nombre, c.id AS curso_id, c.nombre AS curso
                    FROM adm_seccion s JOIN adm_curso c ON c.id = s.curso_id
                    JOIN adm_horario h ON h.seccion_id = s.id
                    WHERE h.docente_id = ? AND h.activa = true AND s.activa = true
                    ORDER BY curso, s.nombre, s.id
                """.trimIndent(), actor.id)
                "ALUMNO" -> jdbc.queryForList("""
                    SELECT DISTINCT s.id, s.nombre, c.id AS curso_id, c.nombre AS curso,
                           d.id AS docente_id, CASE WHEN u.id IS NOT NULL
                               THEN COALESCE(NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), ''), u.email)
                           END AS docente
                    FROM adm_matricula m JOIN adm_seccion s ON s.id = m.seccion_id
                    JOIN adm_curso c ON c.id = s.curso_id AND c.activo = true
                    LEFT JOIN adm_horario h ON h.seccion_id = s.id AND h.activa = true
                    LEFT JOIN adm_perfil d ON d.id = h.docente_id AND d.rol = 'DOCENTE'
                    LEFT JOIN auth_user u ON u.id = d.user_id AND u.is_active = true
                    WHERE m.alumno_id = ? AND m.activa = true AND s.activa = true
                    ORDER BY curso, s.nombre, s.id, docente
                """.trimIndent(), actor.id)
                else -> emptyList()
            }
            val hijos = if (actor.rol == "APODERADO") jdbc.queryForList("""
                SELECT p.id, u.email, COALESCE(NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), ''), u.email) AS nombre,
                    COALESCE((SELECT MIN(s.nombre) FROM adm_matricula m JOIN adm_seccion s ON s.id = m.seccion_id
                        WHERE m.alumno_id = p.id AND m.activa = true AND s.activa = true), '') AS seccion
                FROM adm_apoderado a JOIN adm_apoderado_hijos h ON h.apoderado_id = a.id
                JOIN adm_perfil p ON p.id = h.perfil_id JOIN auth_user u ON u.id = p.user_id
                WHERE a.perfil_id = ? AND p.rol = 'ALUMNO' AND u.is_active = true
                ORDER BY nombre, p.id
            """.trimIndent(), actor.id) else emptyList()
            val responsables = if (actor.rol == "ALUMNO") jdbc.queryForList("""
                SELECT TRIM(CONCAT(u.first_name, ' ', u.last_name)) AS nombre,
                       COALESCE(cc.telefono, a.telefono, '') AS telefono
                FROM adm_apoderado_hijos h JOIN adm_apoderado a ON a.id = h.apoderado_id
                JOIN adm_perfil p ON p.id = a.perfil_id JOIN auth_user u ON u.id = p.user_id
                LEFT JOIN contacto_campus cc ON cc.perfil_id = p.id
                WHERE h.perfil_id = ? AND p.rol = 'APODERADO' AND u.is_active = true
                ORDER BY nombre
            """.trimIndent(), actor.id) else emptyList()
            return@consulta mapOf("id" to actor.id, "rol" to actor.rol, "email" to actor.email, "perfil" to perfil,
                "secciones" to secciones.map { row -> row.mapKeys { it.key.lowercase() } },
                "hijos" to hijos.map { row -> row.mapKeys { it.key.lowercase() } },
                "responsables" to responsables.map { row -> row.mapKeys { it.key.lowercase() } })
        }
    }

    @PutMapping("/api/cuenta/tema")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun actualizarTema(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody datos: TemaCampusDto) {
        val actor = identidad.actor(jwt, *rolesCampus.toTypedArray())
        jdbc.update("UPDATE adm_perfil SET tema_campus = ? WHERE id = ?", datos.tema, actor.id)
    }

    @PutMapping("/api/cuenta/contacto")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun actualizar(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody datos: ContactoCampusDto) {
        val actor = identidad.actor(jwt, *rolesCampus.toTypedArray())
        // Serializa la primera escritura para el mismo perfil.
        jdbc.queryForObject("SELECT id FROM adm_perfil WHERE id = ? FOR UPDATE", Long::class.java, actor.id)
        val telefono = datos.telefono.trim()
        val intereses = datos.intereses.trim()
        if (jdbc.update("UPDATE contacto_campus SET telefono = ?, intereses = ? WHERE perfil_id = ?",
                telefono, intereses, actor.id) == 0) {
            jdbc.update("INSERT INTO contacto_campus(perfil_id, telefono, intereses) VALUES (?, ?, ?)",
                actor.id, telefono, intereses)
        }
    }
}
