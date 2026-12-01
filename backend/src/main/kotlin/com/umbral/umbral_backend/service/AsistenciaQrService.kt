package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** QR vigente que muestra el docente en clase. */
data class QrClaseDTO(val claseId: Long, val token: String, val expira: Instant, val segundos: Long)

/** HU 62: confirmación que ve el alumno tras escanear. */
data class ConfirmacionQrDTO(
    val claseId: Long, val titulo: String, val registrado: LocalDateTime, val yaRegistrada: Boolean, val mensaje: String
)

/**
 * HU 43 y 62: asistencia por QR.
 * El token es UMB1.<claseId>.<expiraEpoch>.<firma> con HMAC-SHA256 de la misma clave del JWT;
 * vence en pocos segundos para que una foto del QR compartida no sirva después.
 */
@Service
class AsistenciaQrService(
    private val jdbc: JdbcTemplate,
    private val identidad: IdentidadAcademica,
    private val jwtKey: SecretKeySpec,
    private val clock: Clock
) {
    /** El docente dueño de una clase abierta obtiene un QR nuevo (la app lo renueva antes de que venza). */
    fun generar(docente: Actor, claseId: Long): QrClaseDTO {
        val clase = clase(claseId) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (clase.docenteId != docente.id) throw ResponseStatusException(HttpStatus.FORBIDDEN)
        identidad.exigirSeccion(docente.id, clase.seccionId)
        if (clase.cerrada) throw ResponseStatusException(HttpStatus.CONFLICT, "La clase ya está cerrada")
        val expira = Instant.now(clock).plusSeconds(VIGENCIA_SEGUNDOS)
        val base = "UMB1.$claseId.${expira.epochSecond}"
        return QrClaseDTO(claseId, "$base.${firmar(base)}", expira, VIGENCIA_SEGUNDOS)
    }

    /** El alumno registra su asistencia; repetir el escaneo no duplica el registro. */
    @Transactional
    fun registrar(alumno: Actor, token: String): ConfirmacionQrDTO {
        val partes = token.trim().split('.')
        if (partes.size != 4 || partes[0] != "UMB1") throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Código QR no válido")
        val claseId = partes[1].toLongOrNull()
        val expira = partes[2].toLongOrNull()
        if (claseId == null || expira == null) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Código QR no válido")
        val esperada = firmar("UMB1.$claseId.$expira").toByteArray()
        if (!MessageDigest.isEqual(esperada, partes[3].toByteArray()))
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Código QR no válido")
        if (Instant.now(clock).epochSecond > expira)
            throw ResponseStatusException(HttpStatus.GONE, "El código QR venció. Pide al docente que lo muestre de nuevo")

        val clase = jdbc.query("SELECT id,docente_id,seccion_id,titulo,cerrada FROM clases_web WHERE id=? FOR UPDATE",
            { rs, _ -> Clase(rs.getLong("id"), rs.getLong("docente_id"), rs.getLong("seccion_id"), rs.getString("titulo"), rs.getBoolean("cerrada")) },
            claseId).singleOrNull() ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "La clase no existe")
        if (clase.cerrada) throw ResponseStatusException(HttpStatus.CONFLICT, "La clase ya está cerrada")
        identidad.exigirMatricula(alumno.id, clase.seccionId)

        val previo = registroDe(claseId, alumno.id)
        if (previo != null) return ConfirmacionQrDTO(claseId, clase.titulo, previo, true, "Tu asistencia ya estaba registrada")

        val ahora = LocalDateTime.now(clock)
        jdbc.update("INSERT INTO asistencias_web(clase_id,alumno_id,registrado,origen) VALUES(?,?,?,'QR')", claseId, alumno.id, ahora)
        // HU 43: aviso interno a los apoderados vinculados (el push con Firebase queda como trabajo futuro).
        identidad.consulta {
            jdbc.update("""INSERT INTO notificaciones_academicas(clase_id,alumno_id,apoderado_id,descripcion,fecha)
                SELECT DISTINCT ?,h.perfil_id,ap.perfil_id,?,? FROM adm_apoderado_hijos h
                JOIN adm_apoderado ap ON ap.id=h.apoderado_id JOIN adm_perfil pp ON pp.id=ap.perfil_id
                JOIN auth_user pu ON pu.id=pp.user_id
                WHERE h.perfil_id=? AND pp.rol='APODERADO' AND pu.is_active=true
                AND NOT EXISTS(SELECT 1 FROM notificaciones_academicas n WHERE n.clase_id=? AND n.alumno_id=h.perfil_id
                    AND n.apoderado_id=ap.perfil_id)""",
                claseId, "Asistencia confirmada por QR: ${clase.titulo} (${ahora.toLocalTime().withNano(0)})", ahora, alumno.id, claseId)
        }
        return ConfirmacionQrDTO(claseId, clase.titulo, ahora, false, "Asistencia registrada")
    }

    /** Historial de asistencias por QR del alumno. */
    fun historial(alumno: Actor): List<ConfirmacionQrDTO> = jdbc.query("""
        SELECT c.id,c.titulo,a.registrado FROM asistencias_web a JOIN clases_web c ON c.id=a.clase_id
        WHERE a.alumno_id=? AND a.registrado IS NOT NULL ORDER BY a.registrado DESC,a.id DESC""",
        { rs, _ -> ConfirmacionQrDTO(rs.getLong("id"), rs.getString("titulo"), rs.getTimestamp("registrado").toLocalDateTime(),
            true, "Asistencia registrada") }, alumno.id)

    private fun registroDe(claseId: Long, alumnoId: Long): LocalDateTime? =
        jdbc.query("SELECT registrado FROM asistencias_web WHERE clase_id=? AND alumno_id=?",
            { rs, _ -> rs.getTimestamp("registrado")?.toLocalDateTime() ?: LocalDateTime.now(clock) }, claseId, alumnoId).firstOrNull()

    private data class Clase(val id: Long, val docenteId: Long, val seccionId: Long, val titulo: String, val cerrada: Boolean)

    private fun clase(id: Long) = jdbc.query("SELECT id,docente_id,seccion_id,titulo,cerrada FROM clases_web WHERE id=?",
        { rs, _ -> Clase(rs.getLong("id"), rs.getLong("docente_id"), rs.getLong("seccion_id"), rs.getString("titulo"), rs.getBoolean("cerrada")) },
        id).singleOrNull()

    private fun firmar(base: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(jwtKey.encoded, "HmacSHA256"))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(base.toByteArray()))
    }

    companion object {
        const val VIGENCIA_SEGUNDOS = 120L
    }
}
