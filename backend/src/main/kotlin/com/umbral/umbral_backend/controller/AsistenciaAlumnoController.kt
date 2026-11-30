package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.ZoneId

data class AsistenciaDiariaDto(val fecha: LocalDate, val estado: String)

@RestController
class AsistenciaAlumnoController(private val jdbc: JdbcTemplate, private val identidad: IdentidadAcademica) {
    @GetMapping("/api/alumno/asistencia")
    fun consultar(@AuthenticationPrincipal jwt: Jwt): List<AsistenciaDiariaDto> =
        registros(identidad.actor(jwt, "ALUMNO").id)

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
}
