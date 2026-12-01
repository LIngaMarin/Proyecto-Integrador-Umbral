package com.umbral.app.domain

enum class Rol(val titulo: String) {
    ALUMNO("Alumno"),
    DOCENTE("Docente"),
    APODERADO("Apoderado"),
}

data class Usuario(val id: Int, val nombre: String, val rol: Rol, val detalle: String)

/** dia: 1 = lunes ... 6 = sábado. Horas en formato "08:00". */
data class Clase(
    val id: Int,
    val curso: String,
    val seccion: String,
    val aula: String,
    val sede: String,
    val dia: Int,
    val horaInicio: String,
    val horaFin: String,
    val docente: String,
)

enum class Dificultad(val texto: String) { FACIL("Fácil"), MEDIA("Media"), DIFICIL("Difícil") }

data class PreguntaPractica(
    val id: Int,
    val tema: String,
    val enunciado: String,
    val opciones: List<String>,
    val correcta: Int, // índice dentro de opciones
    val solucionario: List<String>, // pasos
    val dificultad: Dificultad,
)

data class ProgresoCurso(val curso: String, val completadas: Int, val totales: Int)

/** aciertoPct de 0 a 100. */
data class TemaDebil(val tema: String, val aciertoPct: Int)

/**
 * Promedios sobre 100. El de la sección es anónimo: no expone a otros alumnos.
 * Spring devuelve null si aún no hay datos o si hay menos de 3 compañeros con respuestas (HU 64).
 */
data class Comparativo(val miPromedio: Int?, val promedioSeccion: Int?, val mensaje: String = "")

data class Duda(
    val id: Int,
    val alumno: String,
    val tema: String,
    val texto: String,
    val resuelta: Boolean,
    val respuesta: String?,
)

/** asistenciaPct es null si el alumno no tiene registros de asistencia en los últimos 30 días. */
data class AlumnoSeccion(val id: Int, val nombre: String, val seccion: String, val asistenciaPct: Int?)

data class Hijo(val id: Int, val nombre: String, val seccion: String)

enum class EstadoAsistencia(val texto: String) {
    PRESENTE("Asistió"),
    TARDANZA("Tardanza"),
    FALTA("Faltó"),
}

data class RegistroAsistencia(val fecha: String, val estado: EstadoAsistencia)

data class ResultadoSimulacro(val nombre: String, val fecha: String, val puntaje: Double)

data class SimulacroProgramado(val nombre: String, val fecha: String, val hora: String, val aula: String)

data class AvisoInasistencia(val id: Int, val mensaje: String, val fecha: String, val leida: Boolean)

/** Sesion iniciada: el usuario y el token (JWT) que entrega Spring Boot. */
data class Sesion(val usuario: Usuario, val token: String)

/** Cuenta de prueba que se muestra en el login cuando la app esta en modo demo. */
data class CuentaDemo(val correo: String, val clave: String, val usuario: Usuario)

/** Lo que el alumno marco en la practica: dificultad por pregunta y sus favoritas. */
data class MarcasPractica(
    val dificultades: Map<Int, Dificultad> = emptyMap(),
    val favoritas: Set<Int> = emptySet(),
)
