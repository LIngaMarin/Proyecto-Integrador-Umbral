package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.dto.RegistrarDudaDTO
import com.umbral.umbral_backend.model.Duda
import com.umbral.umbral_backend.repository.DudaRepository
import com.umbral.umbral_backend.security.Actor
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException

/** Imagen guardada de una duda. */
class ImagenDuda(val tipo: String, val datos: ByteArray)

/**
 * HU 59: el alumno envía una foto como duda. Se acepta solo JPEG o PNG de hasta 2 MB,
 * comprobando la firma real del archivo (no solo la extensión), y se guarda en la base,
 * fuera de carpetas públicas. Solo la ven el alumno dueño y el docente del grupo.
 */
@Service
class DudaFotoService(
    private val dudaService: DudaService,
    private val dudas: DudaRepository,
    private val jdbc: JdbcTemplate
) {
    @Transactional
    fun registrar(alumno: Actor, dto: RegistrarDudaDTO, foto: MultipartFile): Duda {
        val bytes = foto.bytes
        if (bytes.isEmpty()) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La foto está vacía")
        if (bytes.size > MAX_BYTES) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La foto supera 2 MB")
        val tipo = tipoReal(bytes) ?: throw ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Solo se aceptan fotos JPEG o PNG")
        val duda = dudaService.registrar(alumno, dto)
        jdbc.update("INSERT INTO dudas_imagen(duda_id,tipo,datos) VALUES(?,?,?)", duda.id, tipo, bytes)
        return duda
    }

    fun deAlumno(alumno: Actor, dudaId: Long): ImagenDuda {
        val duda = dudas.findById(dudaId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        if (duda.alumnoId != alumno.id) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return imagen(dudaId)
    }

    fun deDocente(docente: Actor, dudaId: Long): ImagenDuda {
        val duda = dudas.findById(dudaId).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        dudaService.exigirGrupo(docente, duda.grupoId)
        return imagen(dudaId)
    }

    /** Ids de las dudas del alumno que tienen foto, para marcarlas en la lista. */
    fun conFoto(ids: Collection<Long>): Set<Long> = if (ids.isEmpty()) emptySet() else
        jdbc.query("SELECT duda_id FROM dudas_imagen WHERE duda_id IN (${ids.joinToString(",") { "?" }})",
            { rs, _ -> rs.getLong(1) }, *ids.toTypedArray()).toSet()

    private fun imagen(dudaId: Long) = jdbc.query("SELECT tipo,datos FROM dudas_imagen WHERE duda_id=?",
        { rs, _ -> ImagenDuda(rs.getString("tipo"), rs.getBytes("datos")) }, dudaId).singleOrNull()
        ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "La duda no tiene foto")

    companion object {
        const val MAX_BYTES = 2 * 1024 * 1024

        fun tipoReal(b: ByteArray): String? = when {
            b.size > 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte() -> "image/jpeg"
            b.size > 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() &&
                b[3] == 'G'.code.toByte() -> "image/png"
            else -> null
        }
    }
}
