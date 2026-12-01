package com.umbral.umbral_backend.repository

import com.umbral.umbral_backend.model.ResultadoSimulacro
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
/** Acceso JPA a los resultados almacenados de simulacros. */
interface ResultadoSimulacroRepository : JpaRepository<ResultadoSimulacro, Long> {
    /** Recupera los registros cuyo seccionId coincide con el argumento. */
    fun findBySeccionId(seccionId: Long): List<ResultadoSimulacro>

    /** HU 24: para actualizar en lugar de duplicar si se vuelve a importar el mismo alumno. */
    fun findFirstBySimulacroIdAndAlumnoIdAndSeccionId(simulacroId: Long, alumnoId: Long, seccionId: Long): ResultadoSimulacro?

    /** HU 26: resultados de una sección y simulacro para revisarlos y corregirlos. */
    fun findBySeccionIdAndSimulacroIdOrderByAlumnoIdAsc(seccionId: Long, simulacroId: Long): List<ResultadoSimulacro>
}
