package com.umbral.umbral_backend.model

import jakarta.persistence.*
import java.time.LocalDateTime

/** HU 23: registro de cada aprobación o rechazo de una pregunta del banco. */
@Entity
@Table(name = "decisiones_pregunta")
class DecisionPregunta(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    val preguntaId: Long,
    val docenteId: Long,
    /** APROBADA o RECHAZADA. */
    @Enumerated(EnumType.STRING)
    val decision: EstadoPregunta,
    val motivo: String? = null,
    val fecha: LocalDateTime = LocalDateTime.now()
)
