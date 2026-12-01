package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.dto.ActualizarPreguntaDTO
import com.umbral.umbral_backend.dto.AprobarRechazarDTO
import com.umbral.umbral_backend.dto.HistorialPreguntaDTO
import com.umbral.umbral_backend.dto.PreguntaPracticaDTO
import com.umbral.umbral_backend.model.*
import com.umbral.umbral_backend.repository.DecisionPreguntaRepository
import com.umbral.umbral_backend.repository.PreguntaRepository
import com.umbral.umbral_backend.service.ia.AsistenteIA
import com.umbral.umbral_backend.service.ia.SinIA
import com.umbral.umbral_backend.service.ia.limpiarJsonIA
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.multipart.MultipartFile
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.LocalDate

@Service
/** Coordina las consultas y operaciones de revisión del banco de preguntas. */
class BancoPreguntasService(
    private val preguntaRepository: PreguntaRepository,
    /** HU 23: si es null (pruebas unitarias antiguas) no se registra el historial. */
    private val decisiones: DecisionPreguntaRepository? = null,
    /** HU 19: Gemini cuando hay clave; sin clave se usa la regla matemática verificable. */
    private val ia: AsistenteIA = SinIA,
    private val mapper: ObjectMapper = ObjectMapper()
) {
    /** HU 42: consulta solo preguntas publicadas sin revelar su solución. */
    @Transactional(readOnly = true)
    fun obtenerPreguntasPractica(tema: String, dificultad: Dificultad): List<PreguntaPracticaDTO> {
        val temaNormalizado = normalizarTema(tema)
        return preguntaRepository.findByEstadoAndTemaIgnoreCaseAndDificultad(
            EstadoPregunta.APROBADA, temaNormalizado, dificultad
        ).map(::aPreguntaPracticaDTO)
    }

    /** Lista solo preguntas de docentes que atienden secciones activas del alumno. */
    @Transactional(readOnly = true)
    fun obtenerPreguntasPracticaDeAlumno(
        tema: String,
        dificultad: Dificultad,
        docentesPermitidos: Collection<Long>
    ): List<PreguntaPracticaDTO> {
        val temaNormalizado = normalizarTema(tema)
        if (docentesPermitidos.isEmpty()) return emptyList()
        return preguntaRepository.findByEstadoAndDocenteIdInAndTemaIgnoreCaseAndDificultad(
            EstadoPregunta.APROBADA, docentesPermitidos, temaNormalizado, dificultad
        ).map(::aPreguntaPracticaDTO)
    }

    private fun normalizarTema(tema: String): String {
        if (tema.isBlank()) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "El tema es obligatorio")
        return tema.trim()
    }

    private fun aPreguntaPracticaDTO(pregunta: Pregunta) = PreguntaPracticaDTO(
        pregunta.id, pregunta.enunciado, pregunta.tema, pregunta.dificultad, pregunta.opciones.toList()
    )

    // HU 22: Consultar las preguntas de un docente con filtros opcionales.
    /** Mantiene el filtro docente y combina los filtros opcionales presentes. */
    fun obtenerPreguntas(docenteId: Long, tema: String?, dificultad: Dificultad?): List<Pregunta> =
        when {
            tema != null && dificultad != null ->
                preguntaRepository.findByDocenteIdAndTemaIgnoreCaseAndDificultad(docenteId, tema.trim(), dificultad)
            tema != null -> preguntaRepository.findByDocenteIdAndTemaIgnoreCase(docenteId, tema.trim())
            dificultad != null -> preguntaRepository.findByDocenteIdAndDificultad(docenteId, dificultad)
            else -> preguntaRepository.findByDocenteId(docenteId)
        }

    // HU 18: Extraer preguntas desde boletín (PDF/Imagen)
    /** Importa únicamente el contenido validado del PDF; toda la operación se confirma o revierte junta. */
    @Transactional
    fun extraerPreguntasDeBoletin(file: MultipartFile, docenteId: Long): List<Pregunta> {
        return preguntaRepository.saveAll(ImportadorBoletin.leer(file,docenteId))
    }

    // Genera variantes mediante reglas matemáticas verificables, sin atribuirlas a IA.
    /** Variante matemática de una ecuación lineal verificada; no se presenta como una integración IA. */
    @Transactional
    fun generarVariante(preguntaId: Long, docenteId: Long): Pregunta {
        val original = preguntaRepository.findById(preguntaId).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND,"Pregunta no encontrada")
        }
        if(original.docenteId!=docenteId)throw ResponseStatusException(HttpStatus.FORBIDDEN)
        // HU 19: primero intenta con IA; si no hay clave o la respuesta no es válida, usa la regla.
        varianteConIA(original, docenteId)?.let { return preguntaRepository.save(it) }
        val match=Regex("([+-]?\\d+)\\s*[xX]\\s*([+-])\\s*(\\d+)\\s*=\\s*([+-]?\\d+)").find(original.enunciado)
            ?: throw ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Solo se admiten variantes de ecuaciones lineales ax ± b = c")
        val a=match.groupValues[1].toBigDecimal()
        val b=match.groupValues[3].toBigDecimal().let{if(match.groupValues[2]=="-")it.negate()else it}
        val c=match.groupValues[4].toBigDecimal()
        val x=original.respuestaCorrecta.toBigDecimalOrNull()
            ?: throw ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"La respuesta debe ser numérica")
        if(a.signum()==0 || (a*x+b).compareTo(c)!=0 || x.stripTrailingZeros().scale()>0)
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"La ecuación debe tener una respuesta entera verificada")
        val nuevoA=if(a+java.math.BigDecimal.ONE==java.math.BigDecimal.ZERO)a+java.math.BigDecimal.TWO else a+java.math.BigDecimal.ONE
        val nuevoX=x+java.math.BigDecimal.ONE
        fun texto(n:java.math.BigDecimal)=n.stripTrailingZeros().toPlainString()
        val variante = Pregunta(
            enunciado = "Resuelve ${texto(nuevoA)}x ${if(b.signum()<0)"-" else "+"} ${texto(b.abs())} = ${texto(nuevoA*nuevoX+b)}",
            tema = original.tema,
            dificultad = original.dificultad,
            opciones = listOf(-1,0,1,2).map{texto(nuevoX+it.toBigDecimal())},
            respuestaCorrecta = texto(nuevoX),
            estado = EstadoPregunta.PENDIENTE,
            docenteId = docenteId
        )
        return preguntaRepository.save(variante)
    }

    // HU 20: Revisar, editar y aprobar pregunta
    /** Actualiza los campos del DTO, aprueba la pregunta y limpia el motivo anterior. */
    fun editarYAprobar(id: Long, dto: ActualizarPreguntaDTO): Pregunta {
        val pregunta = preguntaRepository.findById(id).orElseThrow {
            RuntimeException("Pregunta no encontrada con el id: $id")
        }

        pregunta.enunciado = dto.enunciado
        pregunta.tema = dto.tema
        pregunta.dificultad = dto.dificultad
        pregunta.opciones = dto.opciones
        pregunta.respuestaCorrecta = dto.respuestaCorrecta
        pregunta.estado = EstadoPregunta.APROBADA
        pregunta.motivoRechazo = null

        val guardada = preguntaRepository.save(pregunta)
        registrarDecision(guardada, EstadoPregunta.APROBADA, null)
        return guardada
    }

    // HU 21: Rechazar preguntas con motivo
    /** Exige un motivo, lo recorta, cambia el estado y guarda la pregunta rechazada. */
    fun rechazarPregunta(id: Long, dto: AprobarRechazarDTO): Pregunta {
        // Evita consultar el repositorio si el motivo solo contiene espacios.
        require(dto.motivoRechazo.isNotBlank()) { "El motivo de rechazo es obligatorio" }

        val pregunta = preguntaRepository.findById(id).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND, "Pregunta no encontrada con el id: $id")
        }

        pregunta.estado = EstadoPregunta.RECHAZADA
        pregunta.motivoRechazo = dto.motivoRechazo.trim()

        val guardada = preguntaRepository.save(pregunta)
        registrarDecision(guardada, EstadoPregunta.RECHAZADA, guardada.motivoRechazo)
        return guardada
    }

    // HU 23: historial de preguntas aprobadas y rechazadas
    /** Decisiones del docente, lo más reciente primero, con filtros opcionales de decisión, tema y fechas. */
    @Transactional(readOnly = true)
    fun historial(
        docenteId: Long,
        decision: EstadoPregunta? = null,
        tema: String? = null,
        desde: LocalDate? = null,
        hasta: LocalDate? = null
    ): List<HistorialPreguntaDTO> {
        if (decision == EstadoPregunta.PENDIENTE)
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La decisión debe ser APROBADA o RECHAZADA")
        if (desde != null && hasta != null && desde.isAfter(hasta))
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha inicial no puede ser posterior a la final")
        val registros = decisiones?.findByDocenteIdOrderByFechaDescIdDesc(docenteId) ?: return emptyList()
        val preguntas = preguntaRepository.findAllById(registros.map { it.preguntaId }.distinct()).associateBy { it.id }
        val temaBuscado = tema?.trim()?.takeIf { it.isNotEmpty() }
        return registros.mapNotNull { d ->
            val p = preguntas[d.preguntaId] ?: return@mapNotNull null
            if (decision != null && d.decision != decision) return@mapNotNull null
            if (temaBuscado != null && !p.tema.equals(temaBuscado, ignoreCase = true)) return@mapNotNull null
            val dia = d.fecha.toLocalDate()
            if (desde != null && dia.isBefore(desde)) return@mapNotNull null
            if (hasta != null && dia.isAfter(hasta)) return@mapNotNull null
            HistorialPreguntaDTO(d.id, p.id, p.enunciado, p.tema, p.dificultad, d.decision, d.motivo, d.fecha)
        }
    }

    private fun registrarDecision(pregunta: Pregunta, decision: EstadoPregunta, motivo: String?) {
        decisiones?.save(DecisionPregunta(preguntaId = pregunta.id, docenteId = pregunta.docenteId,
            decision = decision, motivo = motivo))
    }

    /** HU 19: pide a Gemini una variante y solo la acepta si trae enunciado, opciones y una correcta válida. */
    private fun varianteConIA(original: Pregunta, docenteId: Long): Pregunta? {
        if (!ia.disponible) return null
        val prompt = """
            Eres docente de una academia preuniversitaria del Perú. Crea UNA variante nueva de la pregunta,
            del mismo tema y dificultad, cambiando los datos o el contexto, con 4 opciones y una sola correcta.
            Responde solo con JSON: {"enunciado": "...", "opciones": ["...","...","...","..."], "respuestaCorrecta": "..."}
            La respuestaCorrecta debe ser exactamente igual a una de las opciones.
            Tema: ${original.tema}
            Dificultad: ${original.dificultad}
            Pregunta original: ${original.enunciado}
            Opciones originales: ${original.opciones.joinToString(" | ")}
            Respuesta correcta original: ${original.respuestaCorrecta}
        """.trimIndent()
        val texto = ia.generar(prompt, json = true) ?: return null
        return try {
            val nodo = mapper.readTree(limpiarJsonIA(texto))
            val enunciado = textoDe(nodo.get("enunciado"))
            val lista = nodo.get("opciones")
            val opciones = if (lista != null && lista.isArray) lista.mapNotNull { textoDe(it) }.filter { it.isNotBlank() }.distinct()
                else emptyList()
            val correcta = textoDe(nodo.get("respuestaCorrecta"))
            val valida = enunciado.isNotBlank() && enunciado.length <= 4000 && enunciado != original.enunciado &&
                opciones.size in 2..6 && opciones.all { it.length <= 255 } && correcta in opciones
            if (!valida) null else Pregunta(
                enunciado = enunciado,
                tema = original.tema,
                dificultad = original.dificultad,
                opciones = opciones,
                respuestaCorrecta = correcta,
                estado = EstadoPregunta.PENDIENTE,
                docenteId = docenteId
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun textoDe(nodo: JsonNode?): String = if (nodo != null && nodo.isString) nodo.asString().trim() else ""
}
