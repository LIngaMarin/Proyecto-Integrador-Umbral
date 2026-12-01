package com.umbral.umbral_backend.repository

import com.umbral.umbral_backend.model.DecisionPregunta
import org.springframework.data.jpa.repository.JpaRepository

/** HU 23: historial de decisiones del docente, lo más reciente primero. */
interface DecisionPreguntaRepository : JpaRepository<DecisionPregunta, Long> {
    fun findByDocenteIdOrderByFechaDescIdDesc(docenteId: Long): List<DecisionPregunta>
}
