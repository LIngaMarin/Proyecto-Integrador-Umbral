package com.umbral.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class ActividadPracticaDto(val id: Long, val nombre: String, val intentos: Long, val aciertos: Long)

@Serializable
data class ResumenPracticasHijoDto(val intentos: Int, val aciertos: Int)
