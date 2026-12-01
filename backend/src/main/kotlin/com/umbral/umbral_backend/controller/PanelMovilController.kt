package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.ClaseMovil
import com.umbral.umbral_backend.service.PanelMovilService
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.PathVariable

@RestController
class PanelMovilController(
    private val identidad: IdentidadAcademica,
    private val panel: PanelMovilService
) {
    @GetMapping("/api/horario")
    fun horario(@AuthenticationPrincipal jwt: Jwt) =
        panel.horario(identidad.actor(jwt, "ALUMNO", "DOCENTE"))

    @GetMapping("/api/apoderado/alumnos/{alumnoId}/horario")
    fun horarioHijo(@AuthenticationPrincipal jwt: Jwt, @PathVariable alumnoId: Long): List<ClaseMovil> {
        val apoderado = identidad.actor(jwt, "APODERADO")
        identidad.exigirHijo(apoderado.id, alumnoId)
        return panel.horarioAlumno(alumnoId)
    }

    @GetMapping("/api/alumno/progreso")
    fun progreso(@AuthenticationPrincipal jwt: Jwt) =
        panel.progreso(identidad.actor(jwt, "ALUMNO").id)

    @GetMapping("/api/alumno/temas-debiles")
    fun temasDebiles(@AuthenticationPrincipal jwt: Jwt) =
        panel.temasDebiles(identidad.actor(jwt, "ALUMNO").id)
}
