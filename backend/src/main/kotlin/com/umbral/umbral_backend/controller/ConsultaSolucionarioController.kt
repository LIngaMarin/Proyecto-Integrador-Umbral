package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.ConsultaSolucionarioService
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/practicas/preguntas")
class ConsultaSolucionarioController(private val service: ConsultaSolucionarioService, private val identidad: IdentidadAcademica) {
    /** GET /{id}/solucionario: delega la consulta y la comprobación del intento previo del alumno. */
    @GetMapping("/{id}/solucionario")
    fun consultar(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) =
        service.consultar(identidad.actor(jwt,"ALUMNO"),id)

    /** POST /{id}/explicacion: HU 53, explicación con IA para el alumno que ya respondió. */
    @PostMapping("/{id}/explicacion")
    fun explicar(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) =
        service.explicar(identidad.actor(jwt,"ALUMNO"),id)
}
