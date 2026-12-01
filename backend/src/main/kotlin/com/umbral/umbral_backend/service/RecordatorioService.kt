package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.slf4j.LoggerFactory
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** HU 39: recordatorio que el docente programa para su sección. */
data class RecordatorioDTO(
    val id: Long, val seccionId: Long, val simulacroId: Long?, val mensaje: String,
    val enviarEn: LocalDateTime, val estado: String, val enviados: Int
)

/** HU 42: próxima clase del docente con su hora y aula. */
data class ProximaClaseDTO(
    val horarioId: Long, val curso: String, val seccion: String, val aula: String,
    val sede: String, val fecha: LocalDate, val horaInicio: String, val horaFin: String
)

/** Un aviso de clase listo para enviarse al docente. */
data class AvisoClase(val horarioId: Long, val docenteId: Long, val email: String, val clase: ProximaClaseDTO)

/**
 * HU 39 y 42: recordatorios por correo.
 * - Simulacro: el docente programa fecha y mensaje; la tarea los envía a los alumnos de la sección.
 * - Próxima clase: la tarea avisa al docente unos minutos antes (una vez por horario y día).
 */
@Service
class RecordatorioService(
    private val jdbc: JdbcTemplate,
    private val identidad: IdentidadAcademica,
    private val correo: CorreoResumen,
    private val clock: Clock
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val hora = DateTimeFormatter.ofPattern("HH:mm")

    // ---------- HU 39 ----------
    @Transactional
    fun programar(docente: Actor, seccionId: Long, simulacroId: Long?, mensaje: String, enviarEn: LocalDateTime): RecordatorioDTO {
        identidad.exigirSeccion(docente.id, seccionId)
        val texto = mensaje.trim()
        if (texto.isEmpty() || texto.length > 500)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El mensaje debe tener entre 1 y 500 caracteres")
        val ahora = LocalDateTime.now(clock)
        if (!enviarEn.isAfter(ahora) || enviarEn.isAfter(ahora.plusYears(1)))
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Indique una fecha futura dentro del próximo año")
        if (simulacroId != null) {
            val existe = identidad.consulta {
                jdbc.queryForObject("""SELECT COUNT(*) FROM adm_simulacro sm JOIN adm_seccion s ON s.curso_id=sm.curso_id
                    WHERE sm.id=? AND s.id=? AND sm.activa=true""", Long::class.java, simulacroId, seccionId) ?: 0L
            }
            if (existe == 0L) throw ResponseStatusException(HttpStatus.NOT_FOUND, "El simulacro no corresponde a la sección")
        }
        val key = GeneratedKeyHolder()
        jdbc.update({ c ->
            c.prepareStatement("""INSERT INTO recordatorios_simulacro(docente_id,seccion_id,simulacro_id,mensaje,enviar_en,estado,enviados,creado)
                VALUES(?,?,?,?,?,'PENDIENTE',0,?)""", arrayOf("id")).apply {
                setLong(1, docente.id); setLong(2, seccionId)
                if (simulacroId == null) setNull(3, java.sql.Types.BIGINT) else setLong(3, simulacroId)
                setString(4, texto); setObject(5, enviarEn); setObject(6, ahora)
            }
        }, key)
        return obtener(key.key!!.toLong())
    }

    fun listar(docente: Actor): List<RecordatorioDTO> =
        jdbc.query("SELECT * FROM recordatorios_simulacro WHERE docente_id=? ORDER BY enviar_en DESC,id DESC",
            { rs, _ -> fila(rs) }, docente.id)

    /** Solo se cancelan los que siguen pendientes. */
    @Transactional
    fun cancelar(docente: Actor, id: Long) {
        val r = jdbc.query("SELECT * FROM recordatorios_simulacro WHERE id=?", { rs, _ -> fila(rs) to rs.getLong("docente_id") }, id)
            .singleOrNull() ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (r.second != docente.id) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        if (r.first.estado != "PENDIENTE") throw ResponseStatusException(HttpStatus.CONFLICT, "El recordatorio ya no está pendiente")
        jdbc.update("UPDATE recordatorios_simulacro SET estado='CANCELADO' WHERE id=?", id)
    }

    /** Envía los recordatorios vencidos a los correos de los alumnos activos de la sección. */
    @Transactional
    fun enviarPendientes(): Int {
        val pendientes = jdbc.query("""SELECT * FROM recordatorios_simulacro WHERE estado='PENDIENTE' AND enviar_en<=?
            ORDER BY enviar_en,id""", { rs, _ -> fila(rs) }, LocalDateTime.now(clock)).take(50)
        pendientes.forEach { r ->
            val correos = identidad.consulta {
                jdbc.query("""SELECT DISTINCT u.email FROM adm_matricula m JOIN adm_perfil p ON p.id=m.alumno_id
                    JOIN auth_user u ON u.id=p.user_id WHERE m.seccion_id=? AND m.activa=true AND p.rol='ALUMNO'
                    AND u.is_active=true""", { rs, _ -> rs.getString("email") }, r.seccionId)
            }.filter { it.isNotBlank() }
            var enviados = 0
            var fallo = false
            correos.forEach { destino ->
                try { correo.enviar(destino, "UMBRAL: recordatorio de simulacro", r.mensaje); enviados++ }
                catch (e: Exception) { fallo = true; logger.warn("No se pudo enviar recordatorio {}: {}", r.id, e.javaClass.simpleName) }
            }
            val estado = when { fallo && enviados == 0 -> "ERROR"; correo.simulado -> "SIMULADO"; else -> "ENVIADO" }
            jdbc.update("UPDATE recordatorios_simulacro SET estado=?,enviados=? WHERE id=?", estado, enviados, r.id)
        }
        return pendientes.size
    }

    private fun obtener(id: Long) = jdbc.query("SELECT * FROM recordatorios_simulacro WHERE id=?", { rs, _ -> fila(rs) }, id).single()

    private fun fila(rs: java.sql.ResultSet) = RecordatorioDTO(
        rs.getLong("id"), rs.getLong("seccion_id"), rs.getObject("simulacro_id")?.let { (it as Number).toLong() },
        rs.getString("mensaje"), rs.getTimestamp("enviar_en").toLocalDateTime(), rs.getString("estado"), rs.getInt("enviados"))

    // ---------- HU 42 ----------
    /** Próxima clase del docente desde ahora (hoy o en los próximos 7 días). Django numera lunes = 0. */
    fun proximaClase(docenteId: Long, desde: LocalDateTime? = null): ProximaClaseDTO? {
        // El valor por defecto se calcula aquí dentro: un default de Kotlin se evaluaría en el proxy, donde clock es null.
        val ahora = desde ?: LocalDateTime.now(clock)
        val clases = clasesDocente(docenteId)
        for (dias in 0..7) {
            val fecha = ahora.toLocalDate().plusDays(dias.toLong())
            val delDia = clases.filter { it.dia == fecha.dayOfWeek.value - 1 }
                .filter { dias > 0 || it.inicio.isAfter(ahora.toLocalTime()) }
                .minByOrNull { it.inicio } ?: continue
            return delDia.aDTO(fecha)
        }
        return null
    }

    /** Clases que empiezan entre ahora y los próximos [minutos] minutos y todavía no se avisaron hoy. */
    fun avisosPendientes(ahora: LocalDateTime, minutos: Long): List<AvisoClase> {
        val hoy = ahora.toLocalDate()
        val hasta = ahora.toLocalTime().plusMinutes(minutos)
        return identidad.consulta {
            jdbc.query("""
                SELECT h.id, h.docente_id, u.email, c.nombre AS curso, s.nombre AS seccion, a.nombre AS aula,
                       sd.nombre AS sede, h.dia_semana, h.hora_inicio, h.hora_fin
                FROM adm_horario h
                JOIN adm_seccion s ON s.id=h.seccion_id AND s.activa=true
                JOIN adm_curso c ON c.id=s.curso_id AND c.activo=true
                JOIN adm_aula a ON a.id=h.aula_id
                JOIN adm_sede sd ON sd.id=a.sede_id
                JOIN adm_perfil p ON p.id=h.docente_id AND p.rol='DOCENTE'
                JOIN auth_user u ON u.id=p.user_id AND u.is_active=true
                WHERE h.activa=true AND h.dia_semana=?
                  AND NOT EXISTS (SELECT 1 FROM recordatorios_clase r WHERE r.horario_id=h.id AND r.fecha=?)
            """.trimIndent(), { rs, _ ->
                val clase = ClaseHorario(rs.getLong("id"), rs.getString("curso"), rs.getString("seccion"),
                    rs.getString("aula"), rs.getString("sede"), rs.getInt("dia_semana"),
                    rs.getObject("hora_inicio", LocalTime::class.java), rs.getObject("hora_fin", LocalTime::class.java))
                AvisoClase(clase.horarioId, rs.getLong("docente_id"), rs.getString("email"), clase.aDTO(hoy))
            }, hoy.dayOfWeek.value - 1, hoy)
        }.filter { aviso ->
            val inicio = LocalTime.parse(aviso.clase.horaInicio)
            inicio.isAfter(ahora.toLocalTime()) && !inicio.isAfter(hasta) && hasta.isAfter(ahora.toLocalTime())
        }
    }

    /** Registra el aviso del día antes de enviarlo (la restricción única evita duplicados) y envía el correo. */
    @Transactional
    fun enviarAvisosDeClase(desde: LocalDateTime? = null, minutos: Long = 30): Int {
        val ahora = desde ?: LocalDateTime.now(clock)
        var enviados = 0
        avisosPendientes(ahora, minutos).forEach { aviso ->
            val estado = try {
                correo.enviar(aviso.email, "UMBRAL: tu próxima clase a las ${aviso.clase.horaInicio}",
                    "Hoy tienes ${aviso.clase.curso} (sección ${aviso.clase.seccion}) de ${aviso.clase.horaInicio} a " +
                        "${aviso.clase.horaFin} en el aula ${aviso.clase.aula}, ${aviso.clase.sede}.")
                enviados++
                if (correo.simulado) "SIMULADO" else "ENVIADO"
            } catch (e: Exception) {
                logger.warn("No se pudo avisar la clase {}: {}", aviso.horarioId, e.javaClass.simpleName)
                "ERROR"
            }
            jdbc.update("INSERT INTO recordatorios_clase(horario_id,fecha,docente_id,estado) VALUES(?,?,?,?)",
                aviso.horarioId, ahora.toLocalDate(), aviso.docenteId, estado)
        }
        return enviados
    }

    private data class ClaseHorario(
        val horarioId: Long, val curso: String, val seccion: String, val aula: String, val sede: String,
        val dia: Int, val inicio: LocalTime, val fin: LocalTime
    ) {
        fun aDTO(fecha: LocalDate) = ProximaClaseDTO(horarioId, curso, seccion, aula, sede, fecha,
            inicio.format(DateTimeFormatter.ofPattern("HH:mm")), fin.format(DateTimeFormatter.ofPattern("HH:mm")))
    }

    private fun clasesDocente(docenteId: Long): List<ClaseHorario> = identidad.consulta {
        jdbc.query("""
            SELECT h.id, c.nombre AS curso, s.nombre AS seccion, a.nombre AS aula, sd.nombre AS sede,
                   h.dia_semana, h.hora_inicio, h.hora_fin
            FROM adm_horario h
            JOIN adm_seccion s ON s.id=h.seccion_id AND s.activa=true
            JOIN adm_curso c ON c.id=s.curso_id AND c.activo=true
            JOIN adm_aula a ON a.id=h.aula_id
            JOIN adm_sede sd ON sd.id=a.sede_id
            WHERE h.activa=true AND h.docente_id=?
        """.trimIndent(), { rs, _ ->
            ClaseHorario(rs.getLong("id"), rs.getString("curso"), rs.getString("seccion"), rs.getString("aula"),
                rs.getString("sede"), rs.getInt("dia_semana"), rs.getObject("hora_inicio", LocalTime::class.java),
                rs.getObject("hora_fin", LocalTime::class.java))
        }, docenteId)
    }
}

/** Tareas programadas de HU 39 y 42. Se apagan con umbral.recordatorios.enabled=false. */
@Component
class ProgramadorRecordatorios(private val service: RecordatorioService, private val env: Environment) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private fun activo() = env.getProperty("umbral.recordatorios.enabled", Boolean::class.java, true)

    @Scheduled(fixedDelayString = "\${umbral.recordatorios.intervalo-ms:60000}", initialDelayString = "\${umbral.recordatorios.intervalo-ms:60000}")
    fun recordatoriosDeSimulacro() {
        if (!activo()) return
        try { service.enviarPendientes() } catch (e: Exception) { logger.warn("Recordatorios de simulacro: {}", e.javaClass.simpleName) }
    }

    @Scheduled(fixedDelayString = "\${umbral.recordatorios.clase-ms:300000}", initialDelayString = "\${umbral.recordatorios.clase-ms:300000}")
    fun avisosDeClase() {
        if (!activo()) return
        val minutos = env.getProperty("umbral.recordatorios.minutos-antes", Long::class.java, 30L)
        try { service.enviarAvisosDeClase(minutos = minutos) } catch (e: Exception) { logger.warn("Avisos de clase: {}", e.javaClass.simpleName) }
    }
}
