package com.umbral.umbral_backend.controller

import com.umbral.umbral_backend.model.Dificultad
import com.umbral.umbral_backend.security.IdentidadAcademica
import com.umbral.umbral_backend.service.TandaPracticaService
import com.umbral.umbral_backend.service.PlantillaPracticaPdf
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*

data class IniciarTandaDTO(@field:Positive val cursoId: Long, val dificultad: Dificultad)
data class ResponderTandaDTO(
    @field:Positive val preguntaId: Long,
    @field:NotBlank @field:Size(max = 255) val respuesta: String
)

@RestController
@RequestMapping("/api/alumno/tandas")
class TandaPracticaController(
    private val identidad: IdentidadAcademica,
    private val tandas: TandaPracticaService,
    private val pdf: PlantillaPracticaPdf
) {
    @GetMapping("/cursos")
    fun cursos(@AuthenticationPrincipal jwt: Jwt) = tandas.cursos(identidad.actor(jwt, "ALUMNO").id)

    @GetMapping("/actual")
    fun actual(@AuthenticationPrincipal jwt: Jwt) = mapOf("practica" to tandas.actual(identidad.actor(jwt, "ALUMNO")))

    @GetMapping("/ultimo-resultado")
    fun ultimoResultado(@AuthenticationPrincipal jwt: Jwt) =
        mapOf("practica" to tandas.ultimoResultado(identidad.actor(jwt, "ALUMNO")))

    @GetMapping("/historial")
    fun historial(@AuthenticationPrincipal jwt: Jwt) = tandas.historial(identidad.actor(jwt, "ALUMNO"))

    @GetMapping("/{id}/solucionario.pdf", produces = [MediaType.APPLICATION_PDF_VALUE])
    fun solucionario(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long): ResponseEntity<ByteArray> {
        val resultado = tandas.resultado(identidad.actor(jwt, "ALUMNO"), id)
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"umbral-practica-$id.pdf\"")
            .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .body(pdf.generar(resultado))
    }

    @PostMapping
    fun iniciar(@AuthenticationPrincipal jwt: Jwt, @Valid @RequestBody dto: IniciarTandaDTO) =
        tandas.iniciar(identidad.actor(jwt, "ALUMNO"), dto.cursoId, dto.dificultad)

    @PutMapping("/{id}/cerrar")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    fun cerrar(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long) =
        tandas.cerrar(identidad.actor(jwt, "ALUMNO"), id)

    @PostMapping("/{id}/respuestas")
    fun responder(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: Long, @Valid @RequestBody dto: ResponderTandaDTO) =
        tandas.responder(identidad.actor(jwt, "ALUMNO"), id, dto.preguntaId, dto.respuesta)
}
