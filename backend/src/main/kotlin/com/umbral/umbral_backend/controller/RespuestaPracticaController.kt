package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.service.RespuestaPracticaService
import com.umbral.umbral_backend.security.IdentidadAcademica
import jakarta.validation.Valid
import jakarta.validation.constraints.*
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*

/** Datos de la respuesta; exige una pregunta válida y una opción no vacía. */
data class RegistrarRespuestaDTO(@field:Positive val preguntaId: Long,
    @field:NotBlank @field:Size(max = 255) val respuesta: String)

@RestController
class RespuestaPracticaController(private val service: RespuestaPracticaService, private val identidad: IdentidadAcademica) {
    /** GET: historial académico propio; la identidad no se recibe como parámetro manipulable. */
    @GetMapping("/api/practicas/respuestas")
    fun historial(@AuthenticationPrincipal jwt: Jwt) = service.historial(identidad.actor(jwt,"ALUMNO"))

    @GetMapping("/api/apoderado/alumnos/{alumnoId}/practicas")
    fun resumenHijo(@AuthenticationPrincipal jwt: Jwt, @PathVariable alumnoId: Long) =
        service.resumenHijo(identidad.actor(jwt, "APODERADO"), alumnoId)

    /** POST: valida el cuerpo y registra la respuesta del alumno identificado por el token. */
    @PostMapping("/api/practicas/respuestas")
    @ResponseStatus(HttpStatus.CREATED)
    fun registrar(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody dto: RegistrarRespuestaDTO) =
        service.registrar(identidad.actor(jwt, "ALUMNO"), dto.preguntaId, dto.respuesta)
}
