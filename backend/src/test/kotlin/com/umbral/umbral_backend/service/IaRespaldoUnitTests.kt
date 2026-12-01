package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.model.*
import com.umbral.umbral_backend.repository.DecisionPreguntaRepository
import com.umbral.umbral_backend.repository.PreguntaRepository
import com.umbral.umbral_backend.repository.SolucionarioRepository
import com.umbral.umbral_backend.dto.AprobarRechazarDTO
import com.umbral.umbral_backend.service.ia.AsistenteIA
import com.umbral.umbral_backend.service.ia.limpiarJsonIA
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.`when`
import org.springframework.web.server.ResponseStatusException
import java.util.Optional

/** HU 19, 23 y 28: la IA se usa si responde algo válido; si no, se usa la regla verificable. */
class IaRespaldoUnitTests {
    /** IA falsa: devuelve siempre el texto indicado (null = sin clave o error). */
    class IaFalsa(private val respuesta: String?) : AsistenteIA {
        var prompts = mutableListOf<String>()
        override val disponible = true
        override fun generar(prompt: String, json: Boolean): String? { prompts += prompt; return respuesta }
    }

    private fun repo(base: Pregunta): PreguntaRepository {
        val repo = Mockito.mock(PreguntaRepository::class.java)
        `when`(repo.findById(base.id)).thenReturn(Optional.of(base))
        `when`(repo.save(Mockito.any(Pregunta::class.java))).thenAnswer { it.getArgument<Pregunta>(0) }
        return repo
    }

    private fun base() = Pregunta(id = 8, enunciado = "2x + 6 = 14", tema = "Algebra", dificultad = Dificultad.FACIL,
        opciones = listOf("2", "4"), respuestaCorrecta = "4", docenteId = 1)

    @Test fun `variante usa la respuesta de Gemini cuando es valida`() {
        val ia = IaFalsa("""```json
            {"enunciado":"Resuelve 5x - 5 = 20","opciones":["3","5","4","6"],"respuestaCorrecta":"5"}
            ```""")
        val variante = BancoPreguntasService(repo(base()), ia = ia).generarVariante(8, 1)
        assertEquals("Resuelve 5x - 5 = 20", variante.enunciado)
        assertEquals("5", variante.respuestaCorrecta)
        assertEquals(EstadoPregunta.PENDIENTE, variante.estado)
        assertTrue(ia.prompts.single().contains("2x + 6 = 14"))
    }

    @Test fun `variante vuelve a la regla si Gemini responde algo invalido o nada`() {
        val invalida = IaFalsa("""{"enunciado":"Otra","opciones":["1","2"],"respuestaCorrecta":"9"}""")
        assertEquals("Resuelve 3x + 6 = 21", BancoPreguntasService(repo(base()), ia = invalida).generarVariante(8, 1).enunciado)
        assertEquals("Resuelve 3x + 6 = 21", BancoPreguntasService(repo(base()), ia = IaFalsa(null)).generarVariante(8, 1).enunciado)
        assertEquals("Resuelve 3x + 6 = 21", BancoPreguntasService(repo(base()), ia = IaFalsa("no es json")).generarVariante(8, 1).enunciado)
    }

    @Test fun `aprobar y rechazar quedan en el historial`() {
        val pendiente = base().also { it.estado = EstadoPregunta.PENDIENTE }
        val repo = repo(pendiente)
        `when`(repo.findAllById(Mockito.anyIterable())).thenReturn(listOf(pendiente))
        val decisiones = Mockito.mock(DecisionPreguntaRepository::class.java)
        val guardadas = mutableListOf<DecisionPregunta>()
        `when`(decisiones.save(Mockito.any(DecisionPregunta::class.java))).thenAnswer {
            it.getArgument<DecisionPregunta>(0).also { d -> guardadas += d }
        }
        `when`(decisiones.findByDocenteIdOrderByFechaDescIdDesc(1)).thenAnswer { guardadas.reversed() }
        val service = BancoPreguntasService(repo, decisiones)
        service.rechazarPregunta(8, AprobarRechazarDTO(motivoRechazo = "Falta una opción"))
        assertEquals(1, guardadas.size)
        assertEquals(EstadoPregunta.RECHAZADA, guardadas[0].decision)
        assertEquals("Falta una opción", guardadas[0].motivo)
        val historial = service.historial(1, decision = EstadoPregunta.RECHAZADA, tema = "algebra")
        assertEquals(1, historial.size)
        assertEquals("2x + 6 = 14", historial[0].enunciado)
        assertTrue(service.historial(1, decision = EstadoPregunta.APROBADA).isEmpty())
        assertTrue(service.historial(1, tema = "Física").isEmpty())
        assertThrows(ResponseStatusException::class.java) { service.historial(1, decision = EstadoPregunta.PENDIENTE) }
    }

    @Test fun `solucionario usa Gemini solo si el ultimo paso llega a la respuesta`() {
        val pregunta = Pregunta(id = 3, enunciado = "Si un lápiz cuesta 2 soles, ¿cuánto cuestan 7?", tema = "Aritmética",
            dificultad = Dificultad.FACIL, opciones = listOf("12", "14"), respuestaCorrecta = "14",
            estado = EstadoPregunta.APROBADA, docenteId = 1)
        val preguntas = Mockito.mock(PreguntaRepository::class.java)
        `when`(preguntas.findById(3)).thenReturn(Optional.of(pregunta))
        val soluciones = Mockito.mock(SolucionarioRepository::class.java)
        `when`(soluciones.save(Mockito.any(Solucionario::class.java))).thenAnswer { it.getArgument<Solucionario>(0) }

        val buena = IaFalsa("""{"pasos":["Cada lápiz cuesta 2 soles","Multiplica 7 × 2","Respuesta: 14"],"erroresComunes":"Sumar en vez de multiplicar"}""")
        val s = SolucionarioService(preguntas, soluciones, buena).generarParaPregunta(3)
        assertTrue(s.pasoAPaso.startsWith("1. Cada lápiz"))
        assertTrue(s.pasoAPaso.contains("3. Respuesta: 14"))
        assertEquals("Sumar en vez de multiplicar", s.explicacionErroresComunes)
        assertEquals(EstadoSolucionario.BORRADOR, s.estado)

        // Si la IA llega a otra respuesta, no se guarda y, al no ser ecuación lineal, se responde 422.
        val mala = IaFalsa("""{"pasos":["Suma 7 + 2","Respuesta: 9"]}""")
        assertThrows(ResponseStatusException::class.java) { SolucionarioService(preguntas, soluciones, mala).generarParaPregunta(3) }
    }

    @Test fun `limpia bloques de codigo que a veces agrega Gemini`() {
        assertEquals("{\"a\":1}", limpiarJsonIA("```json\n{\"a\":1}\n```"))
        assertEquals("{\"a\":1}", limpiarJsonIA("{\"a\":1}"))
    }
}
