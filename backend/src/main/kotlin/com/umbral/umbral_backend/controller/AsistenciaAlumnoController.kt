package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.TandaPracticaService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class AsistenciaDiariaDto(val fecha: LocalDate, val estado: String)
data class AsistenciaClaseDto(
    val id: Long, val cursoId: Long, val curso: String, val titulo: String, val fecha: LocalDateTime, val presente: Boolean,
)

@RestController
class AsistenciaAlumnoController(
    private val jdbc: JdbcTemplate, private val identidad: IdentidadAcademica, private val tandas: TandaPracticaService,
) {
    @GetMapping("/api/alumno/asistencia")
    fun consultar(@AuthenticationPrincipal jwt: Jwt): List<AsistenciaDiariaDto> =
        registros(identidad.actor(jwt, "ALUMNO").id)

    @GetMapping("/api/alumno/asistencia/clases")
    fun consultarClases(@AuthenticationPrincipal jwt: Jwt): List<AsistenciaClaseDto> =
        clases(identidad.actor(jwt, "ALUMNO").id)

    @GetMapping("/api/apoderado/hijos/{alumnoId}/asistencia/clases")
    fun consultarClasesHijo(@AuthenticationPrincipal jwt: Jwt, @PathVariable alumnoId: Long): List<AsistenciaClaseDto> {
        identidad.exigirHijo(identidad.actor(jwt, "APODERADO").id, alumnoId)
        return clases(alumnoId)
    }

    @GetMapping("/api/apoderado/hijos/{alumnoId}/cursos")
    fun consultarCursosHijo(@AuthenticationPrincipal jwt: Jwt, @PathVariable alumnoId: Long) =
        identidad.exigirHijo(identidad.actor(jwt, "APODERADO").id, alumnoId).let { tandas.cursos(alumnoId) }

    @GetMapping("/api/apoderado/hijos/{alumnoId}/asistencia")
    fun consultarHijo(@AuthenticationPrincipal jwt: Jwt, @PathVariable alumnoId: Long): List<AsistenciaDiariaDto> {
        identidad.exigirHijo(identidad.actor(jwt, "APODERADO").id, alumnoId)
        return registros(alumnoId)
    }

    private fun registros(alumnoId: Long): List<AsistenciaDiariaDto> {
        val hoy = LocalDate.now(ZoneId.of("America/Lima"))
        // Usa la misma asistencia diaria que consulta el portal del apoderado.
        return identidad.consulta {
            jdbc.query(
                """
                SELECT fecha, estado FROM adm_asistencia
                WHERE alumno_id = ? AND fecha BETWEEN ? AND ?
                ORDER BY fecha DESC
                """.trimIndent(),
                { rs, _ -> AsistenciaDiariaDto(rs.getDate("fecha").toLocalDate(), rs.getString("estado")) },
                alumnoId, hoy.minusDays(29), hoy
            )
        }
    }

    private fun clases(alumnoId: Long): List<AsistenciaClaseDto> = identidad.consulta {
        jdbc.query(
            """
            SELECT cl.id, cl.titulo, cl.fin, c.id AS curso_id, c.nombre AS curso, COALESCE(a.presente, false) AS presente
            FROM clases_web cl
            JOIN adm_seccion s ON s.id = cl.seccion_id
            JOIN adm_curso c ON c.id = s.curso_id
            LEFT JOIN asistencias_web a ON a.clase_id = cl.id AND a.alumno_id = ?
            WHERE cl.cerrada = true AND cl.fin >= ? AND (
                a.id IS NOT NULL
                OR EXISTS (SELECT 1 FROM notificaciones_academicas n
                           WHERE n.clase_id = cl.id AND n.alumno_id = ?)
                OR EXISTS (SELECT 1 FROM adm_matricula m WHERE m.seccion_id = cl.seccion_id
                           AND m.alumno_id = ? AND m.activa = true AND m.creado_en <= cl.fin)
            )
            ORDER BY cl.fin DESC, cl.id DESC
            """.trimIndent(),
            { rs, _ -> AsistenciaClaseDto(rs.getLong("id"), rs.getLong("curso_id"), rs.getString("curso"), rs.getString("titulo"),
                rs.getObject("fin", LocalDateTime::class.java), rs.getBoolean("presente")) },
            alumnoId, LocalDate.now(ZoneId.of("America/Lima")).minusDays(29).atStartOfDay(), alumnoId, alumnoId,
        )
    }
}
