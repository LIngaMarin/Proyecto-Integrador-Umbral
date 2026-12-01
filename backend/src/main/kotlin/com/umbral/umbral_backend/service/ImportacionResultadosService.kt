package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.dto.TemaDebilDTO
import com.umbral.umbral_backend.model.ResultadoSimulacro
import com.umbral.umbral_backend.repository.ResultadoSimulacroRepository
import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper

/** Una fila del archivo que no se pudo importar. */
data class ErrorFila(val fila: Int, val mensaje: String)

/** HU 24: resumen de la importación. */
data class ReporteImportacion(val importados: Int, val actualizados: Int, val errores: List<ErrorFila>)

/** HU 26: un resultado tal como lo ve y corrige el docente. */
data class ResultadoDocenteDTO(
    val id: Long, val simulacroId: Long, val alumnoId: Long, val seccionId: Long,
    val puntaje: Double, val temasIncorrectos: List<String>
)

/** HU 26: el resultado corregido y los temas débiles ya recalculados de la sección. */
data class CorreccionDTO(val resultado: ResultadoDocenteDTO, val temasDebiles: List<TemaDebilDTO>)

/**
 * HU 24 y 26: importa resultados de simulacro desde un CSV y permite corregirlos.
 * Plantilla: alumno_id,puntaje,temas_incorrectos (temas separados por ';', puntaje de 0 a 20).
 * Las filas válidas se guardan; las inválidas se reportan con su número de fila.
 */
@Service
class ImportacionResultadosService(
    private val repository: ResultadoSimulacroRepository,
    private val identidad: IdentidadAcademica,
    private val jdbc: JdbcTemplate,
    private val simulacros: SimulacroService,
    private val mapper: ObjectMapper
) {
    val plantilla = "alumno_id,puntaje,temas_incorrectos\n2,14.5,Ecuaciones;Fracciones\n"

    @Transactional
    fun importar(docente: Actor, seccionId: Long, simulacroId: Long, archivo: MultipartFile): ReporteImportacion {
        identidad.exigirSeccion(docente.id, seccionId)
        exigirSimulacroDeSeccion(simulacroId, seccionId)
        if (archivo.isEmpty) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo está vacío")
        if (archivo.size > MAX_BYTES) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo supera 1 MB")
        val nombre = archivo.originalFilename.orEmpty().lowercase()
        if (nombre.isNotEmpty() && !nombre.endsWith(".csv") && !nombre.endsWith(".txt"))
            throw ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use la plantilla CSV")

        val lineas = archivo.bytes.toString(Charsets.UTF_8).removePrefix("﻿").lines()
        if (lineas.count { it.isNotBlank() } > MAX_FILAS + 1)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo supera $MAX_FILAS filas")

        var importados = 0
        var actualizados = 0
        val errores = mutableListOf<ErrorFila>()
        val vistos = mutableSetOf<Long>()
        lineas.forEachIndexed { indice, cruda ->
            val fila = indice + 1
            val linea = cruda.trim()
            if (linea.isEmpty() || (fila == 1 && linea.lowercase().startsWith("alumno"))) return@forEachIndexed
            val celdas = linea.split(',', limit = 3).map { it.trim() }
            val alumnoId = celdas.getOrNull(0)?.toLongOrNull()
            val puntaje = celdas.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
            val temas = celdas.getOrNull(2).orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val error = when {
                celdas.size < 2 -> "Faltan columnas: se espera alumno_id,puntaje,temas_incorrectos"
                alumnoId == null || alumnoId <= 0 -> "alumno_id debe ser un número positivo"
                puntaje == null || puntaje.isNaN() || puntaje < 0.0 || puntaje > 20.0 -> "puntaje debe estar entre 0 y 20"
                temas.any { it.length > 255 } -> "Un tema supera 255 caracteres"
                !vistos.add(alumnoId!!) -> "El alumno $alumnoId está repetido en el archivo"
                !matriculado(alumnoId!!, seccionId) -> "El alumno $alumnoId no está matriculado en la sección"
                else -> null
            }
            if (error != null) {
                errores += ErrorFila(fila, error)
                return@forEachIndexed
            }
            val json = mapper.writeValueAsString(temas)
            val existente = repository.findFirstBySimulacroIdAndAlumnoIdAndSeccionId(simulacroId, alumnoId!!, seccionId)
            if (existente != null) {
                existente.puntaje = puntaje!!
                existente.temasIncorrectosJson = json
                repository.save(existente)
                actualizados++
            } else {
                repository.save(ResultadoSimulacro(simulacroId = simulacroId, alumnoId = alumnoId,
                    seccionId = seccionId, puntaje = puntaje!!, temasIncorrectosJson = json))
                importados++
            }
        }
        return ReporteImportacion(importados, actualizados, errores)
    }

    @Transactional(readOnly = true)
    fun listar(docente: Actor, seccionId: Long, simulacroId: Long): List<ResultadoDocenteDTO> {
        identidad.exigirSeccion(docente.id, seccionId)
        return repository.findBySeccionIdAndSimulacroIdOrderByAlumnoIdAsc(seccionId, simulacroId).map(::aDTO)
    }

    /** HU 26: corrige puntaje y temas; los temas débiles se recalculan con los datos corregidos. */
    @Transactional
    fun corregir(docente: Actor, resultadoId: Long, puntaje: Double, temas: List<String>): CorreccionDTO {
        val resultado = repository.findById(resultadoId).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND, "Resultado no encontrado")
        }
        identidad.exigirSeccion(docente.id, resultado.seccionId)
        if (puntaje.isNaN() || puntaje < 0.0 || puntaje > 20.0)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El puntaje debe estar entre 0 y 20")
        val limpios = temas.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (limpios.any { it.length > 255 } || limpios.size > 50)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Temas inválidos")
        resultado.puntaje = puntaje
        resultado.temasIncorrectosJson = mapper.writeValueAsString(limpios)
        val guardado = repository.saveAndFlush(resultado)
        return CorreccionDTO(aDTO(guardado), simulacros.calcularTemasDebiles(guardado.seccionId))
    }

    private fun matriculado(alumnoId: Long, seccionId: Long): Boolean = identidad.consulta {
        jdbc.queryForObject("""SELECT COUNT(*) FROM adm_matricula m JOIN adm_perfil p ON p.id=m.alumno_id
            WHERE m.alumno_id=? AND m.seccion_id=? AND m.activa=true AND p.rol='ALUMNO'""",
            Long::class.java, alumnoId, seccionId) ?: 0L
    } > 0L

    /** El simulacro debe estar activo y ser del mismo curso que la sección. */
    private fun exigirSimulacroDeSeccion(simulacroId: Long, seccionId: Long) {
        val coincide = identidad.consulta {
            jdbc.queryForObject("""SELECT COUNT(*) FROM adm_simulacro sm JOIN adm_seccion s ON s.curso_id=sm.curso_id
                WHERE sm.id=? AND s.id=? AND sm.activa=true""", Long::class.java, simulacroId, seccionId) ?: 0L
        }
        if (coincide == 0L) throw ResponseStatusException(HttpStatus.NOT_FOUND, "El simulacro no corresponde a la sección")
    }

    private fun aDTO(r: ResultadoSimulacro): ResultadoDocenteDTO {
        val nodo = runCatching { mapper.readTree(r.temasIncorrectosJson) }.getOrNull()
        val temas = if (nodo != null && nodo.isArray) nodo.mapNotNull { if (it.isString) it.asString() else null } else emptyList()
        return ResultadoDocenteDTO(r.id, r.simulacroId, r.alumnoId, r.seccionId, r.puntaje, temas)
    }

    private companion object {
        const val MAX_BYTES = 1_048_576L
        const val MAX_FILAS = 2000
    }
}
