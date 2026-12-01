package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.ImportacionResultadosService
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

/** HU 26: datos para corregir un resultado importado. */
data class CorregirResultadoDTO(
    @field:DecimalMin("0.0") @field:DecimalMax("20.0") val puntaje: Double,
    val temasIncorrectos: List<String> = emptyList()
)

/** HU 24 y 26: importar resultados de simulacro desde CSV, revisarlos y corregirlos. */
@RestController
class ResultadosSimulacroController(
    private val service: ImportacionResultadosService,
    private val identidad: IdentidadAcademica
) {
    /** Plantilla CSV para que el docente llene los resultados. */
    @GetMapping("/api/docente/resultados/plantilla")
    fun plantilla(@AuthenticationPrincipal jwt: Jwt): ResponseEntity<String> {
        identidad.actor(jwt, "DOCENTE")
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"plantilla_resultados.csv\"")
            .contentType(MediaType("text", "csv", Charsets.UTF_8))
            .body(service.plantilla)
    }

    @PostMapping("/api/docente/secciones/{seccionId}/simulacros/{simulacroId}/resultados")
    fun importar(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable seccionId: Long,
        @PathVariable simulacroId: Long,
        @RequestParam("file") file: MultipartFile
    ) = service.importar(identidad.actor(jwt, "DOCENTE"), seccionId, simulacroId, file)

    @GetMapping("/api/docente/secciones/{seccionId}/simulacros/{simulacroId}/resultados")
    fun listar(@AuthenticationPrincipal jwt: Jwt, @PathVariable seccionId: Long, @PathVariable simulacroId: Long) =
        service.listar(identidad.actor(jwt, "DOCENTE"), seccionId, simulacroId)

    @PutMapping("/api/docente/resultados/{id}")
    fun corregir(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @Valid @RequestBody dto: CorregirResultadoDTO) =
        service.corregir(identidad.actor(jwt, "DOCENTE"), id, dto.puntaje, dto.temasIncorrectos)
}
