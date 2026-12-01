package com.umbral.app.domain

/**
 * Funciones nuevas de la app (rama web adaptada a Spring):
 * asistencia por QR (HU 43, 62), simulacro con cronómetro (HU 49) y dudas con foto (HU 59, 60).
 * Implementaciones: ServiciosMovilRemote (Spring) y ServiciosMovilDemo (sin servidor).
 */
interface ServiciosMovil {
    /** true si los datos son de demostración: las pantallas lo muestran con AvisoDemo. */
    val esDemo: Boolean

    // ---- Asistencia por QR ----
    suspend fun registrarAsistenciaQr(codigo: String): Result<ConfirmacionQr>
    suspend fun historialQr(): Result<List<ConfirmacionQr>>
    suspend fun clasesAbiertas(): Result<List<ClaseAbierta>>
    suspend fun seccionesDocente(): Result<List<SeccionCuenta>>
    suspend fun crearClase(seccionId: Long, titulo: String, minutos: Int): Result<ClaseAbierta>
    suspend fun qrDeClase(claseId: Long): Result<QrClase>

    // ---- Simulacro con cronómetro ----
    suspend fun armarSimulacro(cantidad: Int, minutos: Int): Result<SimulacroCronometrado>
    suspend fun entregarSimulacro(id: Long, respuestas: Map<Long, String>): Result<ResultadoCronometrado>

    // ---- Dudas del alumno ----
    suspend fun seccionesAlumno(): Result<List<SeccionCuenta>>
    suspend fun misDudas(): Result<List<MiDuda>>
    suspend fun enviarDuda(seccion: SeccionCuenta, tema: String, texto: String, fotoJpeg: ByteArray?): Result<Unit>
    suspend fun respuestaDeDuda(id: Long): Result<String>
}

data class ConfirmacionQr(val claseId: Long, val titulo: String, val registrado: String, val yaRegistrada: Boolean, val mensaje: String)
data class ClaseAbierta(val id: Long, val titulo: String, val seccionId: Long, val fin: String)
data class QrClase(val claseId: Long, val codigo: String, val segundos: Long)

/** Sección del usuario; en el alumno trae el docente al que se le envían las dudas. */
data class SeccionCuenta(val id: Long, val nombre: String, val curso: String, val docenteId: Long?, val docente: String?) {
    val etiqueta: String get() = "$curso · $nombre" + (docente?.let { " · $it" } ?: "")
}

data class PreguntaCronometrada(val id: Long, val enunciado: String, val tema: String, val opciones: List<String>)
data class SimulacroCronometrado(val id: Long, val limiteSegundos: Int, val preguntas: List<PreguntaCronometrada>)
data class DetalleCronometrado(val preguntaId: Long, val tema: String, val respuesta: String?, val correcta: String, val acierto: Boolean)
data class ResultadoCronometrado(
    val correctas: Int, val total: Int, val puntaje: Double, val fueraDeTiempo: Boolean, val detalle: List<DetalleCronometrado>,
)

/** HU 60: estado visible de la duda. */
data class MiDuda(val id: Long, val tema: String, val texto: String, val fecha: String, val respondida: Boolean, val resuelta: Boolean)
