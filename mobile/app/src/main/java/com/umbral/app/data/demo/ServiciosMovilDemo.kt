package com.umbral.app.data.demo

import com.umbral.app.domain.ClaseAbierta
import com.umbral.app.domain.ConfirmacionQr
import com.umbral.app.domain.DetalleCronometrado
import com.umbral.app.domain.ErrorUmbral
import com.umbral.app.domain.MiDuda
import com.umbral.app.domain.PreguntaCronometrada
import com.umbral.app.domain.QrClase
import com.umbral.app.domain.ResultadoCronometrado
import com.umbral.app.domain.SeccionCuenta
import com.umbral.app.domain.ServiciosMovil
import com.umbral.app.domain.SimulacroCronometrado
import kotlinx.coroutines.delay

/**
 * Versión sin servidor para presentar las pantallas nuevas.
 * Todo vive en memoria y las pantallas muestran el aviso "DEMO".
 * En la demo, el QR es válido si empieza con "UMB1."; el cronómetro y la corrección son locales.
 */
class ServiciosMovilDemo : ServiciosMovil {
    override val esDemo = true

    private val seccion = SeccionCuenta(1, "Sección A", "Matemática", docenteId = 1, docente = "Prof. Ruiz")
    private val clases = mutableListOf(ClaseAbierta(1, "Álgebra · repaso", 1, "hoy 12:00"))
    private val asistencias = mutableListOf<ConfirmacionQr>()
    private val dudas = mutableListOf(
        MiDuda(1, "Fracciones", "¿Por qué se invierte la segunda fracción al dividir?", "ayer 18:20", respondida = true, resuelta = false),
    )
    private val banco = listOf(
        Pair(PreguntaCronometrada(1, "Resuelve 2x + 6 = 14", "Ecuaciones", listOf("2", "4", "6", "8")), "4"),
        Pair(PreguntaCronometrada(2, "¿Cuánto es 3/4 + 1/4?", "Fracciones", listOf("1", "1/2", "4/8", "3/16")), "1"),
        Pair(PreguntaCronometrada(3, "El 20 % de 150 es…", "Porcentajes", listOf("15", "20", "30", "35")), "30"),
        Pair(PreguntaCronometrada(4, "Área de un cuadrado de lado 5", "Geometría", listOf("10", "20", "25", "30")), "25"),
        Pair(PreguntaCronometrada(5, "Si 5 lápices cuestan S/ 10, 8 cuestan…", "Regla de tres", listOf("S/ 12", "S/ 14", "S/ 16", "S/ 18")), "S/ 16"),
    )

    override suspend fun registrarAsistenciaQr(codigo: String): Result<ConfirmacionQr> {
        delay(300)
        if (!codigo.trim().startsWith("UMB1.")) return Result.failure(ErrorUmbral.Servidor(400))
        val previa = asistencias.firstOrNull()
        if (previa != null) return Result.success(previa.copy(yaRegistrada = true, mensaje = "Tu asistencia ya estaba registrada"))
        val nueva = ConfirmacionQr(1, "Álgebra · repaso", "hoy", false, "Asistencia registrada")
        asistencias += nueva
        return Result.success(nueva)
    }

    override suspend fun historialQr() = Result.success(asistencias.toList())
    override suspend fun clasesAbiertas() = Result.success(clases.toList())
    override suspend fun seccionesDocente() = Result.success(listOf(seccion))

    override suspend fun crearClase(seccionId: Long, titulo: String, minutos: Int): Result<ClaseAbierta> {
        val clase = ClaseAbierta(clases.size + 1L, titulo, seccionId, "en $minutos min")
        clases += clase
        return Result.success(clase)
    }

    override suspend fun qrDeClase(claseId: Long) =
        Result.success(QrClase(claseId, "UMB1.$claseId.demo.${System.currentTimeMillis() / 1000}", 120))

    /** Preguntas del último simulacro armado, con su respuesta correcta (solo en memoria). */
    private var enCurso: List<Pair<PreguntaCronometrada, String>> = emptyList()

    override suspend fun armarSimulacro(cantidad: Int, minutos: Int): Result<SimulacroCronometrado> {
        enCurso = banco.shuffled().take(cantidad.coerceIn(1, banco.size)).map { it.first to it.second }
        return Result.success(SimulacroCronometrado(1, minutos * 60, enCurso.map { it.first }))
    }

    override suspend fun entregarSimulacro(id: Long, respuestas: Map<Long, String>): Result<ResultadoCronometrado> {
        val detalle = enCurso.map { (p, correcta) ->
            DetalleCronometrado(p.id, p.tema, respuestas[p.id], correcta, respuestas[p.id] == correcta)
        }
        val ok = detalle.count { it.acierto }
        val puntaje = if (detalle.isEmpty()) 0.0 else Math.round(ok * 20.0 / detalle.size * 100) / 100.0
        return Result.success(ResultadoCronometrado(ok, detalle.size, puntaje, false, detalle))
    }

    override suspend fun seccionesAlumno() = Result.success(listOf(seccion))
    override suspend fun misDudas() = Result.success(dudas.toList())

    override suspend fun enviarDuda(seccion: SeccionCuenta, tema: String, texto: String, fotoJpeg: ByteArray?): Result<Unit> {
        delay(300)
        dudas.add(0, MiDuda(dudas.size + 1L, tema.ifBlank { "Sin tema" }, texto + if (fotoJpeg != null) " 📷" else "", "ahora", false, false))
        return Result.success(Unit)
    }

    override suspend fun respuestaDeDuda(id: Long): Result<String> =
        if (id == 1L) Result.success("Dividir es multiplicar por el inverso: a/b ÷ c/d = a/b × d/c.")
        else Result.failure(ErrorUmbral.Servidor(404))
}
