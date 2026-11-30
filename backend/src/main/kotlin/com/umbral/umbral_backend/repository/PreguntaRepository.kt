package com.umbral.umbral_backend.repository

import com.umbral.umbral_backend.model.Dificultad
import com.umbral.umbral_backend.model.EstadoPregunta
import com.umbral.umbral_backend.model.Pregunta
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
/** Acceso JPA a preguntas; Spring Data deriva filtros de los nombres de estos métodos. */
interface PreguntaRepository : JpaRepository<Pregunta, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findOneById(id: Long): Pregunta?

    fun findByEstadoAndTemaIgnoreCaseAndDificultad(
        estado: EstadoPregunta,
        tema: String,
        dificultad: Dificultad
    ): List<Pregunta>

    fun findByEstadoAndDocenteIdInAndTemaIgnoreCaseAndDificultad(
        estado: EstadoPregunta,
        docenteId: Collection<Long>,
        tema: String,
        dificultad: Dificultad
    ): List<Pregunta>

    /** Busca exclusivamente por el identificador docente. */
    fun findByDocenteId(docenteId: Long): List<Pregunta>

    /** Combina el filtro de docente con una coincidencia de tema. */
    fun findByDocenteIdAndTemaIgnoreCase(docenteId: Long, tema: String): List<Pregunta>

    /** Combina el filtro de docente con el valor de dificultad. */
    fun findByDocenteIdAndDificultad(docenteId: Long, dificultad: Dificultad): List<Pregunta>

    /** Aplica simultáneamente docente, tema y dificultad. */
    fun findByDocenteIdAndTemaIgnoreCaseAndDificultad(
        docenteId: Long,
        tema: String,
        dificultad: Dificultad
    ): List<Pregunta>
}
