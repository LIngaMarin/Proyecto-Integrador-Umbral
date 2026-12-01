package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.model.EstadoPregunta
import com.umbral.umbral_backend.repository.PreguntaRepository
import com.umbral.umbral_backend.security.Actor
import com.umbral.umbral_backend.security.IdentidadAcademica
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.time.LocalDateTime

/** Pregunta del simulacro sin la respuesta correcta. */
data class PreguntaSimulacroDTO(val id: Long, val enunciado: String, val tema: String, val opciones: List<String>)

/** HU 49: simulacro armado con su tiempo límite. */
data class SimulacroPracticaDTO(
    val id: Long, val inicio: LocalDateTime, val limiteSegundos: Int, val preguntas: List<PreguntaSimulacroDTO>
)

/** Detalle de corrección por pregunta (se muestra al entregar). */
data class DetalleSimulacroDTO(val preguntaId: Long, val tema: String, val respuesta: String?, val correcta: String, val acierto: Boolean)

/** HU 49: resultado corregido automáticamente. */
data class ResultadoSimulacroPracticaDTO(
    val id: Long, val correctas: Int, val total: Int, val puntaje: Double,
    val fueraDeTiempo: Boolean, val segundosUsados: Long, val detalle: List<DetalleSimulacroDTO>
)

/** Simulacro anterior del alumno. */
data class SimulacroHistorialDTO(val id: Long, val inicio: LocalDateTime, val correctas: Int?, val total: Int, val puntaje: Double?)

/**
 * HU 49 y 52: simulacro con cronómetro desde la app.
 * Arma preguntas aprobadas de los docentes del alumno, corrige en el servidor (la app nunca recibe la clave)
 * y guarda cada respuesta en respuestas_practica para que los temas débiles se actualicen.
 */
@Service
class SimulacroPracticaService(
    private val jdbc: JdbcTemplate,
    private val preguntas: PreguntaRepository,
    private val identidad: IdentidadAcademica,
    private val mapper: ObjectMapper,
    private val clock: Clock
) {
    @Transactional
    fun armar(alumno: Actor, cantidad: Int, minutos: Int): SimulacroPracticaDTO {
        if (cantidad !in 1..40) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La cantidad debe estar entre 1 y 40")
        if (minutos !in 1..180) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El tiempo debe estar entre 1 y 180 minutos")
        val docentes = identidad.docentesDisponiblesParaPractica(alumno.id)
        if (docentes.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND, "No tienes cursos con preguntas disponibles")
        val ids = docentes.flatMap { d ->
            jdbc.query("SELECT id FROM preguntas WHERE estado=? AND docente_id=?", { rs, _ -> rs.getLong(1) },
                EstadoPregunta.APROBADA.name, d)
        }.distinct().shuffled().take(cantidad)
        if (ids.isEmpty()) throw ResponseStatusException(HttpStatus.NOT_FOUND, "Todavía no hay preguntas aprobadas")
        val porId = preguntas.findAllById(ids).associateBy { it.id }
        val elegidas = ids.mapNotNull { porId[it] }
        val inicio = LocalDateTime.now(clock)
        val limite = minutos * 60
        val key = GeneratedKeyHolder()
        jdbc.update({ c ->
            c.prepareStatement("INSERT INTO simulacros_movil(alumno_id,preguntas,limite_segundos,inicio,total) VALUES(?,?,?,?,?)",
                arrayOf("id")).apply {
                setLong(1, alumno.id); setString(2, mapper.writeValueAsString(elegidas.map { it.id }))
                setInt(3, limite); setObject(4, inicio); setInt(5, elegidas.size)
            }
        }, key)
        return SimulacroPracticaDTO(key.key!!.toLong(), inicio, limite,
            elegidas.map { PreguntaSimulacroDTO(it.id, it.enunciado, it.tema, it.opciones.shuffled()) })
    }

    /** Corrige una sola vez; si llega pasado el tiempo (con 30 s de tolerancia por la red) se marca fuera de tiempo. */
    @Transactional
    fun entregar(alumno: Actor, simulacroId: Long, respuestas: Map<Long, String>): ResultadoSimulacroPracticaDTO {
        val fila = jdbc.query("SELECT * FROM simulacros_movil WHERE id=? FOR UPDATE", { rs, _ ->
            Triple(rs.getLong("alumno_id"), rs.getString("preguntas"), rs.getTimestamp("fin")) to
                (rs.getTimestamp("inicio").toLocalDateTime() to rs.getInt("limite_segundos"))
        }, simulacroId).singleOrNull() ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val (datos, tiempos) = fila
        if (datos.first != alumno.id) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        if (datos.third != null) throw ResponseStatusException(HttpStatus.CONFLICT, "Este simulacro ya fue entregado")

        val ids = mapper.readTree(datos.second).mapNotNull { it.asLong() }
        val porId = preguntas.findAllById(ids).associateBy { it.id }
        val ahora = LocalDateTime.now(clock)
        val usados = java.time.Duration.between(tiempos.first, ahora).seconds
        val fuera = usados > tiempos.second + TOLERANCIA_SEGUNDOS
        val detalle = ids.mapNotNull { porId[it] }.map { p ->
            val r = respuestas[p.id]?.trim()?.takeIf { it.isNotEmpty() && it.length <= 255 }
            val ok = r != null && r == p.respuestaCorrecta.trim()
            if (r != null) jdbc.update("INSERT INTO respuestas_practica(pregunta_id,alumno_id,respuesta,correcta,fecha) VALUES(?,?,?,?,?)",
                p.id, alumno.id, r, ok, ahora)
            DetalleSimulacroDTO(p.id, p.tema, r, p.respuestaCorrecta, ok)
        }
        val correctas = detalle.count { it.acierto }
        val puntaje = if (detalle.isEmpty()) 0.0 else Math.round(correctas * 20.0 / detalle.size * 100) / 100.0
        jdbc.update("UPDATE simulacros_movil SET fin=?,correctas=?,puntaje=? WHERE id=?", ahora, correctas, puntaje, simulacroId)
        return ResultadoSimulacroPracticaDTO(simulacroId, correctas, detalle.size, puntaje, fuera, usados, detalle)
    }

    fun historial(alumno: Actor): List<SimulacroHistorialDTO> =
        jdbc.query("SELECT id,inicio,correctas,total,puntaje FROM simulacros_movil WHERE alumno_id=? ORDER BY inicio DESC,id DESC",
            { rs, _ -> SimulacroHistorialDTO(rs.getLong("id"), rs.getTimestamp("inicio").toLocalDateTime(),
                rs.getObject("correctas")?.let { (it as Number).toInt() }, rs.getInt("total"),
                rs.getObject("puntaje")?.let { (it as Number).toDouble() }) }, alumno.id)

    companion object {
        const val TOLERANCIA_SEGUNDOS = 30
    }
}
