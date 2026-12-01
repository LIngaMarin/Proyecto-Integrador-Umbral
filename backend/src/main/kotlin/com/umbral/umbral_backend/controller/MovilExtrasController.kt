package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.dto.RegistrarDudaDTO
import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.AsistenciaQrService
import com.umbral.umbral_backend.service.DudaFotoService
import com.umbral.umbral_backend.service.ImagenDuda
import com.umbral.umbral_backend.service.MovilExtrasService
import com.umbral.umbral_backend.service.SimulacroPracticaService
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

data class EscanearQrDTO(@field:NotBlank @field:Size(max = 200) val token: String)
data class ArmarSimulacroDTO(val cantidad: Int = 10, val minutos: Int = 20)
data class EntregarSimulacroDTO(val respuestas: Map<Long, String> = emptyMap())

/** Rutas que usa la app móvil: QR (HU 43/62), simulacro con cronómetro (HU 49), comparativo (HU 64),
 *  alumnos del docente (HU 55) y duda con foto (HU 59). */
@RestController
class MovilExtrasController(
    private val identidad: IdentidadAcademica,
    private val qr: AsistenciaQrService,
    private val extras: MovilExtrasService,
    private val simulacros: SimulacroPracticaService,
    private val fotos: DudaFotoService
) {
    // ----- QR de asistencia -----
    @GetMapping("/api/docente/clases/{id}/qr")
    fun qrClase(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) = qr.generar(identidad.actor(jwt, "DOCENTE"), id)

    @PostMapping("/api/alumno/asistencia/qr")
    fun escanear(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody dto: EscanearQrDTO) =
        qr.registrar(identidad.actor(jwt, "ALUMNO"), dto.token)

    @GetMapping("/api/alumno/asistencia/qr")
    fun historialQr(@AuthenticationPrincipal jwt: Jwt) = qr.historial(identidad.actor(jwt, "ALUMNO"))

    // ----- Comparativo y alumnos -----
    @GetMapping("/api/alumno/comparativo")
    fun comparativo(@AuthenticationPrincipal jwt: Jwt) = extras.comparativo(identidad.actor(jwt, "ALUMNO"))

    @GetMapping("/api/docente/alumnos")
    fun alumnos(@AuthenticationPrincipal jwt: Jwt) = extras.alumnosDocente(identidad.actor(jwt, "DOCENTE"))

    // ----- Simulacro con cronómetro -----
    @PostMapping("/api/alumno/simulacros-practica") @ResponseStatus(HttpStatus.CREATED)
    fun armar(@AuthenticationPrincipal jwt: Jwt, @RequestBody(required = false) dto: ArmarSimulacroDTO?) =
        (dto ?: ArmarSimulacroDTO()).let { simulacros.armar(identidad.actor(jwt, "ALUMNO"), it.cantidad, it.minutos) }

    @PostMapping("/api/alumno/simulacros-practica/{id}/entregar")
    fun entregar(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @RequestBody dto: EntregarSimulacroDTO) =
        simulacros.entregar(identidad.actor(jwt, "ALUMNO"), id, dto.respuestas)

    @GetMapping("/api/alumno/simulacros-practica")
    fun historialSimulacros(@AuthenticationPrincipal jwt: Jwt) = simulacros.historial(identidad.actor(jwt, "ALUMNO"))

    // ----- Duda con foto -----
    @PostMapping("/api/alumno/dudas/foto", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE]) @ResponseStatus(HttpStatus.CREATED)
    fun dudaConFoto(
        @AuthenticationPrincipal jwt: Jwt,
        @RequestParam docenteId: Long,
        @RequestParam seccionId: Long,
        @RequestParam(required = false) tema: String?,
        @RequestParam texto: String,
        @RequestParam("foto") foto: MultipartFile
    ): Map<String, Any?> {
        if (docenteId <= 0 || seccionId <= 0 || texto.isBlank() || texto.length > 4000 || (tema?.length ?: 0) > 255)
            throw org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de la duda inválidos")
        val duda = fotos.registrar(identidad.actor(jwt, "ALUMNO"), RegistrarDudaDTO(docenteId, seccionId, null, tema, texto), foto)
        return mapOf("id" to duda.id, "estado" to duda.estado, "fecha" to duda.fecha, "conFoto" to true)
    }

    @GetMapping("/api/alumno/dudas/{id}/foto")
    fun fotoAlumno(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) = imagen(fotos.deAlumno(identidad.actor(jwt, "ALUMNO"), id))

    @GetMapping("/api/docente/dudas/{id}/foto")
    fun fotoDocente(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) = imagen(fotos.deDocente(identidad.actor(jwt, "DOCENTE"), id))

    private fun imagen(i: ImagenDuda): ResponseEntity<ByteArray> = ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(i.tipo))
        .cacheControl(CacheControl.noStore())
        .body(i.datos)
}
