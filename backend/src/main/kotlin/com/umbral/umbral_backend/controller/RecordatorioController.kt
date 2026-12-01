package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.RecordatorioService
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

/** HU 39: datos para programar un recordatorio de simulacro. */
data class ProgramarRecordatorioDTO(
    @field:Positive val seccionId: Long,
    @field:Positive val simulacroId: Long? = null,
    @field:NotBlank @field:Size(max = 500) val mensaje: String,
    val enviarEn: LocalDateTime
)

/** HU 39 y 42: recordatorios del docente. */
@RestController
class RecordatorioController(private val service: RecordatorioService, private val identidad: IdentidadAcademica) {
    @PostMapping("/api/docente/recordatorios") @ResponseStatus(HttpStatus.CREATED)
    fun programar(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody dto: ProgramarRecordatorioDTO) =
        service.programar(identidad.actor(jwt, "DOCENTE"), dto.seccionId, dto.simulacroId, dto.mensaje, dto.enviarEn)

    @GetMapping("/api/docente/recordatorios")
    fun listar(@AuthenticationPrincipal jwt: Jwt) = service.listar(identidad.actor(jwt, "DOCENTE"))

    @DeleteMapping("/api/docente/recordatorios/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancelar(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) =
        service.cancelar(identidad.actor(jwt, "DOCENTE"), id)

    /** HU 42: próxima clase del docente (hora y aula). 204 si no tiene clases en la semana. */
    @GetMapping("/api/docente/proxima-clase")
    fun proximaClase(@AuthenticationPrincipal jwt: Jwt): ResponseEntity<Any> {
        val clase = service.proximaClase(identidad.actor(jwt, "DOCENTE").id)
        return if (clase == null) ResponseEntity.noContent().build() else ResponseEntity.ok(clase)
    }
}
