package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.stereotype.Service
import org.springframework.jdbc.core.JdbcTemplate
import java.time.Clock
import java.time.LocalDate

/** HU 64: mi rendimiento frente al promedio de la sección, sin datos de otros alumnos. */
data class ComparativoDTO(
    val seccion: String?,
    val miPromedio: Int?,
    val promedioSeccion: Int?,
    val miPuntajeSimulacro: Double?,
    val promedioSimulacroSeccion: Double?,
    val mensaje: String
)

/** HU 55: alumno de una sección del docente. */
data class AlumnoSeccionDTO(val id: Long, val nombre: String, val seccion: String, val seccionId: Long, val asistenciaPct: Int?)

/** Consultas de lectura para la app móvil que Spring todavía no tenía. */
@Service
class MovilExtrasService(private val jdbc: JdbcTemplate, private val identidad: IdentidadAcademica, private val clock: Clock) {

    /**
     * HU 64: el promedio de sección solo se muestra si al menos [MINIMO_ANONIMO] compañeros tienen datos,
     * para que no se pueda deducir el resultado de una persona. Nunca devuelve ids ni notas individuales.
     */
    fun comparativo(alumno: Actor): ComparativoDTO {
        val seccion = identidad.consulta {
            jdbc.query("""SELECT s.id,s.nombre FROM adm_matricula m JOIN adm_seccion s ON s.id=m.seccion_id
                WHERE m.alumno_id=? AND m.activa=true AND s.activa=true ORDER BY s.id""",
                { rs, _ -> rs.getLong("id") to (rs.getString("nombre") ?: "Sección ${rs.getLong("id")}") }, alumno.id).firstOrNull()
        } ?: return ComparativoDTO(null, null, null, null, null, "No tienes una matrícula activa")

        val companeros = identidad.consulta {
            jdbc.query("""SELECT DISTINCT m.alumno_id FROM adm_matricula m JOIN adm_perfil p ON p.id=m.alumno_id
                WHERE m.seccion_id=? AND m.activa=true AND p.rol='ALUMNO' AND m.alumno_id<>?""",
                { rs, _ -> rs.getLong(1) }, seccion.first, alumno.id)
        }
        // Porcentaje de acierto en prácticas por alumno (sólo se usan agregados).
        val aciertos = jdbc.query("""SELECT alumno_id, SUM(CASE WHEN correcta THEN 1 ELSE 0 END) AS ok, COUNT(*) AS total
            FROM respuestas_practica GROUP BY alumno_id""",
            { rs, _ -> rs.getLong("alumno_id") to rs.getInt("ok") * 100.0 / rs.getInt("total") }).toMap()
        val mio = aciertos[alumno.id]?.let { Math.round(it).toInt() }
        val otros = companeros.mapNotNull { aciertos[it] }
        val promedio = if (otros.size >= MINIMO_ANONIMO) Math.round(otros.average()).toInt() else null

        val puntajes = jdbc.query("SELECT alumno_id, AVG(puntaje) AS p FROM resultados_simulacro WHERE seccion_id=? GROUP BY alumno_id",
            { rs, _ -> rs.getLong("alumno_id") to rs.getDouble("p") }, seccion.first).toMap()
        val miSim = puntajes[alumno.id]?.let { redondear(it) }
        val otrosSim = companeros.mapNotNull { puntajes[it] }
        val promSim = if (otrosSim.size >= MINIMO_ANONIMO) redondear(otrosSim.average()) else null

        val mensaje = when {
            mio == null -> "Resuelve prácticas para ver tu comparativo"
            promedio == null -> "Aún no hay suficientes compañeros con datos para mostrar el promedio"
            mio >= promedio -> "Estás en o sobre el promedio de tu sección"
            else -> "Estás por debajo del promedio: repasa tus temas débiles"
        }
        return ComparativoDTO(seccion.second, mio, promedio, miSim, promSim, mensaje)
    }

    /** HU 55: alumnos activos de las secciones del docente con su % de asistencia de los últimos 30 días. */
    fun alumnosDocente(docente: Actor): List<AlumnoSeccionDTO> {
        val alumnos = identidad.consulta {
            jdbc.query("""SELECT DISTINCT p.id, u.email, COALESCE(u.first_name,'') AS fn, s.id AS sid, s.nombre AS seccion
                FROM adm_horario h JOIN adm_seccion s ON s.id=h.seccion_id AND s.activa=true
                JOIN adm_matricula m ON m.seccion_id=s.id AND m.activa=true
                JOIN adm_perfil p ON p.id=m.alumno_id AND p.rol='ALUMNO'
                JOIN auth_user u ON u.id=p.user_id AND u.is_active=true
                WHERE h.docente_id=? AND h.activa=true ORDER BY s.nombre, p.id""",
                { rs, _ -> listOf(rs.getLong("id"), rs.getString("fn").ifBlank { rs.getString("email").substringBefore('@') },
                    rs.getLong("sid"), rs.getString("seccion") ?: "") }, docente.id)
        }
        val desde = LocalDate.now(clock).minusDays(30)
        val asistencia = runCatching {
            jdbc.query("""SELECT alumno_id, SUM(CASE WHEN estado IN ('PRESENTE','TARDANZA') THEN 1 ELSE 0 END) AS ok, COUNT(*) AS total
                FROM adm_asistencia WHERE fecha>=? GROUP BY alumno_id""",
                { rs, _ -> rs.getLong("alumno_id") to rs.getInt("ok") * 100 / rs.getInt("total") }, desde).toMap()
        }.getOrDefault(emptyMap())
        return alumnos.map {
            val id = it[0] as Long
            AlumnoSeccionDTO(id, it[1] as String, it[3] as String, it[2] as Long, asistencia[id])
        }
    }

    private fun redondear(v: Double) = Math.round(v * 100) / 100.0

    companion object {
        const val MINIMO_ANONIMO = 3
    }
}
