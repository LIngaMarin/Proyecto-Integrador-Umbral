package com.umbral.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class SimulacroAlumnoDto(val id: Long, val nombre: String, val fecha: String)

@Serializable
data class AsistenciaAlumnoDto(val fecha: String, val estado: String)

@Serializable
data class AsistenciaClaseDto(val id: Long, val curso: String, val titulo: String, val fecha: String,
                             val presente: Boolean, val cursoId: Long = 0)
