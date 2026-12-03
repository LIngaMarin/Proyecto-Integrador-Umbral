package com.umbral.umbral_backend.controller

import com.fasterxml.jackson.annotation.JsonAlias
import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.security.PasswordAcademico
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

class CambiarClaveDTO(
    @param:JsonAlias("clave_actual") val claveActual: String,
    @param:JsonAlias("clave_nueva") val claveNueva: String
)

/** Permite a alumnos, docentes y apoderados cambiar su propia contraseña con su acceso vigente. */
@RestController
class CuentaClaveController(
    private val jdbc: JdbcTemplate,
    private val identidad: IdentidadAcademica,
    private val passwords: PasswordAcademico
) {
    @PutMapping("/api/cuenta/clave")
    fun cambiar(@AuthenticationPrincipal jwt: Jwt, @RequestBody dto: CambiarClaveDTO): Map<String, String> {
        identidad.actor(jwt, "ALUMNO", "DOCENTE", "APODERADO")
        val userId = jwt.getClaimAsString("user_id")?.toLongOrNull()
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (dto.claveNueva.length < 8 || dto.claveNueva.length > 128 || dto.claveNueva.isBlank())
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña nueva debe tener al menos 8 caracteres")
        val guardada = identidad.consulta {
            jdbc.queryForList("SELECT password FROM auth_user WHERE id=?", userId).firstOrNull()?.get("password") as? String
        } ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (!passwords.coincide(dto.claveActual, guardada))
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual es incorrecta")
        jdbc.update("UPDATE auth_user SET password=? WHERE id=?", passwords.codificar(dto.claveNueva), userId)
        jdbc.update("UPDATE adm_perfil SET debe_cambiar_clave=false WHERE user_id=?", userId)
        return mapOf("detalle" to "Contraseña actualizada.")
    }
}
