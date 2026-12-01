package com.umbral.umbral_backend.service

import com.nimbusds.jose.*
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jwt.*
import com.umbral.umbral_backend.model.*
import com.umbral.umbral_backend.repository.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.*
import java.security.SecureRandom
import java.time.*
import java.util.Base64
import java.util.Date
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** HU 23, 24, 26, 29, 39, 42, 43, 49, 55, 59, 62 y 64 con HTTP real, JWT firmado y la base de pruebas. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MovilDocenteHttpTests {
    @LocalServerPort var port: Int = 0
    @Autowired lateinit var preguntas: PreguntaRepository
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var recordatorios: RecordatorioService
    @Autowired lateinit var jwtKey: SecretKeySpec
    private val json = ObjectMapper()
    private val lima = ZoneId.of("America/Lima")

    companion object {
        val secret = ByteArray(48).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        @JvmStatic @DynamicPropertySource fun config(r: DynamicPropertyRegistry) { r.add("umbral.jwt.secret") { secret } }
    }

    fun token(user: Long): String {
        val claims = JWTClaimsSet.Builder().claim("user_id", user.toString()).claim("token_type", "access")
            .expirationTime(Date.from(Instant.now().plusSeconds(600))).build()
        return SignedJWT(JWSHeader(JWSAlgorithm.HS256), claims).also { it.sign(MACSigner(secret)) }.serialize()
    }

    fun request(method: String, path: String, user: Long?, body: String? = null): HttpResponse<String> {
        val b = HttpRequest.newBuilder(URI("http://localhost:$port$path")).header("Content-Type", "application/json")
        user?.let { b.header("Authorization", "Bearer ${token(it)}") }
        return HttpClient.newHttpClient().send(b.method(method, body?.let { HttpRequest.BodyPublishers.ofString(it) }
            ?: HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString())
    }

    /** Envía multipart/form-data: campos de texto y un archivo. */
    fun multipart(path: String, user: Long, campos: Map<String, String>, archivo: String, nombre: String,
                  tipo: String, datos: ByteArray): HttpResponse<ByteArray> {
        val limite = "umbral" + UUID.randomUUID()
        val out = java.io.ByteArrayOutputStream()
        campos.forEach { (k, v) -> out.write("--$limite\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n".toByteArray()) }
        out.write("--$limite\r\nContent-Disposition: form-data; name=\"$archivo\"; filename=\"$nombre\"\r\nContent-Type: $tipo\r\n\r\n".toByteArray())
        out.write(datos); out.write("\r\n--$limite--\r\n".toByteArray())
        val req = HttpRequest.newBuilder(URI("http://localhost:$port$path"))
            .header("Content-Type", "multipart/form-data; boundary=$limite")
            .header("Authorization", "Bearer ${token(user)}")
            .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())).build()
        return HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofByteArray())
    }

    fun get(path: String, user: Long): HttpResponse<ByteArray> = HttpClient.newHttpClient().send(
        HttpRequest.newBuilder(URI("http://localhost:$port$path")).header("Authorization", "Bearer ${token(user)}").GET().build(),
        HttpResponse.BodyHandlers.ofByteArray())

    fun pregunta(estado: EstadoPregunta = EstadoPregunta.APROBADA, docenteId: Long = 1, tema: String = "Movil"): Pregunta =
        preguntas.saveAndFlush(Pregunta(enunciado = "Pregunta ${UUID.randomUUID()}", tema = tema, dificultad = Dificultad.FACIL,
            opciones = listOf("2", "4"), respuestaCorrecta = "4", estado = estado, docenteId = docenteId))

    @Test fun `HU 23 historial de aprobadas y rechazadas solo del docente`() {
        val p = pregunta(EstadoPregunta.PENDIENTE, tema = "Historial")
        assertEquals(200, request("PUT", "/api/docente/preguntas/${p.id}/rechazar", 1, """{"motivoRechazo":"Ambigua"}""").statusCode())
        val h = request("GET", "/api/docente/preguntas/historial?docenteId=1&decision=RECHAZADA&tema=historial", 1)
        assertEquals(200, h.statusCode())
        assertTrue(h.body().contains(p.enunciado))
        assertTrue(h.body().contains("Ambigua"))
        assertFalse(request("GET", "/api/docente/preguntas/historial?docenteId=1&decision=APROBADA&tema=historial", 1).body().contains(p.enunciado))
        assertEquals(403, request("GET", "/api/docente/preguntas/historial?docenteId=1", 5).statusCode())
        assertEquals(400, request("GET", "/api/docente/preguntas/historial?docenteId=1&desde=2026-12-10&hasta=2026-12-01", 1).statusCode())
    }

    @Test fun `HU 29 errores comunes con respaldo sin IA`() {
        val p = pregunta(tema = "Errores")
        val ahora = LocalDateTime.now()
        jdbc.update("INSERT INTO respuestas_practica(pregunta_id,alumno_id,respuesta,correcta,fecha) VALUES(?,?,?,?,?)", p.id, 2, "2", false, ahora)
        jdbc.update("INSERT INTO respuestas_practica(pregunta_id,alumno_id,respuesta,correcta,fecha) VALUES(?,?,?,?,?)", p.id, 2, "4", true, ahora)
        jdbc.update("INSERT INTO respuestas_practica(pregunta_id,alumno_id,respuesta,correcta,fecha) VALUES(?,?,?,?,?)", p.id, 4, "4", true, ahora)
        val r = request("GET", "/api/docente/preguntas/${p.id}/errores-comunes", 1)
        assertEquals(200, r.statusCode())
        val nodo = json.readTree(r.body())
        assertEquals(2, nodo.get("intentos").asInt())
        assertEquals(1, nodo.get("incorrectas").asInt())
        assertEquals("2", nodo.get("errores").get(0).get("respuesta").asString())
        assertFalse(nodo.get("generadoPorIA").asBoolean())
        assertEquals(403, request("GET", "/api/docente/preguntas/${p.id}/errores-comunes", 5).statusCode())
    }

    @Test fun `HU 24 y 26 importa CSV, reporta filas malas y corrige recalculando temas`() {
        assertTrue(request("GET", "/api/docente/resultados/plantilla", 1).body().startsWith("alumno_id,puntaje"))
        val csv = "alumno_id,puntaje,temas_incorrectos\n2,15,Ecuaciones;Fracciones\n4,12,\n2,10,\nabc,5,\n9,25,\n"
        val r = multipart("/api/docente/secciones/1/simulacros/1/resultados", 1, emptyMap(), "file", "r.csv", "text/csv", csv.toByteArray())
        assertEquals(200, r.statusCode(), String(r.body()))
        val reporte = json.readTree(r.body())
        assertEquals(1, reporte.get("importados").asInt() + reporte.get("actualizados").asInt())
        assertEquals(listOf(3, 4, 5, 6), reporte.get("errores").mapNotNull { it.get("fila").asInt() })

        val lista = json.readTree(request("GET", "/api/docente/secciones/1/simulacros/1/resultados", 1).body())
        val id = lista.first { it.get("alumnoId").asLong() == 2L }.get("id").asLong()
        val c = request("PUT", "/api/docente/resultados/$id", 1, """{"puntaje":18,"temasIncorrectos":["Geometría Correcta"]}""")
        assertEquals(200, c.statusCode(), c.body())
        assertTrue(c.body().contains("Geometría Correcta"))
        assertEquals(403, request("PUT", "/api/docente/resultados/$id", 5, """{"puntaje":18}""").statusCode())
        assertEquals(400, request("PUT", "/api/docente/resultados/$id", 1, """{"puntaje":21}""").statusCode())
        // Simulacro de otro curso o sección ajena.
        assertEquals(404, multipart("/api/docente/secciones/1/simulacros/2/resultados", 1, emptyMap(), "file", "r.csv", "text/csv", csv.toByteArray()).statusCode())
        assertEquals(403, multipart("/api/docente/secciones/2/simulacros/2/resultados", 1, emptyMap(), "file", "r.csv", "text/csv", csv.toByteArray()).statusCode())
    }

    @Test fun `HU 39 programa, envia una vez y no deja tocar recordatorios ajenos`() {
        val manana = LocalDateTime.now(lima).plusDays(1).withNano(0)
        val r = request("POST", "/api/docente/recordatorios", 1,
            """{"seccionId":1,"simulacroId":1,"mensaje":"Mañana es el simulacro","enviarEn":"$manana"}""")
        assertEquals(201, r.statusCode(), r.body())
        val id = json.readTree(r.body()).get("id").asLong()
        assertEquals(400, request("POST", "/api/docente/recordatorios", 1,
            """{"seccionId":1,"mensaje":"Pasado","enviarEn":"${manana.minusDays(3)}"}""").statusCode())
        assertEquals(403, request("POST", "/api/docente/recordatorios", 1,
            """{"seccionId":2,"mensaje":"Ajena","enviarEn":"$manana"}""").statusCode())
        assertEquals(403, request("DELETE", "/api/docente/recordatorios/$id", 5).statusCode())

        jdbc.update("UPDATE recordatorios_simulacro SET enviar_en=? WHERE id=?", LocalDateTime.now(lima).minusMinutes(1), id)
        recordatorios.enviarPendientes()
        val fila = jdbc.queryForMap("SELECT estado,enviados FROM recordatorios_simulacro WHERE id=?", id).mapKeys { it.key.lowercase() }
        assertEquals("SIMULADO", fila["estado"])
        assertEquals(1, (fila["enviados"] as Number).toInt())
        recordatorios.enviarPendientes()
        assertEquals(1, (jdbc.queryForObject("SELECT enviados FROM recordatorios_simulacro WHERE id=?", Int::class.java, id)))
        assertEquals(409, request("DELETE", "/api/docente/recordatorios/$id", 1).statusCode())
    }

    @Test fun `HU 42 avisa la proxima clase con hora y aula una sola vez`() {
        val lunes = LocalDateTime.of(2030, 1, 7, 8, 45) // lunes; la clase demo es de 09:00 a 10:00
        val avisos = recordatorios.avisosPendientes(lunes, 30).filter { it.docenteId == 1L }
        assertEquals(1, avisos.size)
        assertEquals("Aula demo", avisos[0].clase.aula)
        assertEquals("09:00", avisos[0].clase.horaInicio)
        assertTrue(recordatorios.avisosPendientes(lunes.withHour(8).withMinute(0), 30).none { it.docenteId == 1L })
        assertTrue(recordatorios.enviarAvisosDeClase(lunes, 30) >= 1)
        assertEquals(0, recordatorios.enviarAvisosDeClase(lunes, 30))
        val proxima = recordatorios.proximaClase(1, lunes.withHour(10).withMinute(30))
        assertEquals(LocalDate.of(2030, 1, 14), proxima?.fecha)
        assertEquals(200, request("GET", "/api/docente/proxima-clase", 1).statusCode())
    }

    @Test fun `HU 43 y 62 QR de asistencia con firma, vencimiento y aviso al apoderado`() {
        val fin = LocalDateTime.now(lima).plusHours(2).withNano(0)
        val clase = json.readTree(request("POST", "/api/docente/clases", 1, """{"seccionId":1,"titulo":"Clase QR","fin":"$fin"}""").body())
        val claseId = clase.get("id").asLong()
        assertEquals(403, request("GET", "/api/docente/clases/$claseId/qr", 5).statusCode())
        val qr = request("GET", "/api/docente/clases/$claseId/qr", 1)
        assertEquals(200, qr.statusCode())
        val tokenQr = json.readTree(qr.body()).get("token").asString()

        val primera = request("POST", "/api/alumno/asistencia/qr", 2, """{"token":"$tokenQr"}""")
        assertEquals(200, primera.statusCode(), primera.body())
        assertFalse(json.readTree(primera.body()).get("yaRegistrada").asBoolean())
        assertTrue(json.readTree(request("POST", "/api/alumno/asistencia/qr", 2, """{"token":"$tokenQr"}""").body()).get("yaRegistrada").asBoolean())
        assertEquals(403, request("POST", "/api/alumno/asistencia/qr", 4, """{"token":"$tokenQr"}""").statusCode())
        assertEquals(400, request("POST", "/api/alumno/asistencia/qr", 2, """{"token":"${tokenQr.dropLast(2)}xx"}""").statusCode())

        val vencido = "UMB1.$claseId.${Instant.now().epochSecond - 5}"
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(jwtKey.encoded, "HmacSHA256")) }
        val firma = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(vencido.toByteArray()))
        assertEquals(410, request("POST", "/api/alumno/asistencia/qr", 2, """{"token":"$vencido.$firma"}""").statusCode())

        assertTrue(request("GET", "/api/apoderado/alumnos/2/notificaciones", 3).body().contains("Asistencia confirmada por QR"))
        assertTrue(request("GET", "/api/alumno/asistencia/qr", 2).body().contains("Clase QR"))
    }

    @Test fun `HU 64 comparativo no expone datos de otros alumnos`() {
        val r = request("GET", "/api/alumno/comparativo", 2)
        assertEquals(200, r.statusCode())
        val nodo = json.readTree(r.body())
        assertTrue(nodo.get("promedioSeccion").isNull) // solo hay un alumno en la sección demo
        assertFalse(r.body().contains("alumnoId"))
        assertFalse(r.body().contains("otro-alumno"))
        assertEquals(403, request("GET", "/api/alumno/comparativo", 1).statusCode())
    }

    @Test fun `HU 55 docente ve solo alumnos de sus secciones`() {
        val r = request("GET", "/api/docente/alumnos", 1)
        assertEquals(200, r.statusCode())
        val ids = json.readTree(r.body()).mapNotNull { it.get("id").asLong() }
        assertTrue(2L in ids)
        assertFalse(4L in ids)
    }

    @Test fun `HU 49 simulacro con cronometro corrige en el servidor`() {
        pregunta(tema = "Simulacro"); pregunta(tema = "Simulacro")
        val armado = request("POST", "/api/alumno/simulacros-practica", 2, """{"cantidad":2,"minutos":5}""")
        assertEquals(201, armado.statusCode(), armado.body())
        assertFalse(armado.body().contains("respuestaCorrecta"))
        val nodo = json.readTree(armado.body())
        val id = nodo.get("id").asLong()
        assertEquals(300, nodo.get("limiteSegundos").asInt())
        val ids = nodo.get("preguntas").mapNotNull { it.get("id").asLong() }
        // La primera se responde bien y las demás con una opción que no existe.
        val claves = preguntas.findAllById(ids).associate { it.id to it.respuestaCorrecta }
        val respuestas = ids.mapIndexed { i, p -> "\"$p\":\"${if (i == 0) claves.getValue(p) else "ninguna"}\"" }.joinToString(",")
        assertEquals(404, request("POST", "/api/alumno/simulacros-practica/$id/entregar", 4, """{"respuestas":{$respuestas}}""").statusCode())
        val r = request("POST", "/api/alumno/simulacros-practica/$id/entregar", 2, """{"respuestas":{$respuestas}}""")
        assertEquals(200, r.statusCode(), r.body())
        val res = json.readTree(r.body())
        assertEquals(ids.size, res.get("total").asInt())
        assertEquals(1, res.get("correctas").asInt())
        assertFalse(res.get("fueraDeTiempo").asBoolean())
        assertEquals(409, request("POST", "/api/alumno/simulacros-practica/$id/entregar", 2, """{"respuestas":{}}""").statusCode())

        val tarde = json.readTree(request("POST", "/api/alumno/simulacros-practica", 2, """{"cantidad":1,"minutos":1}""").body()).get("id").asLong()
        jdbc.update("UPDATE simulacros_movil SET inicio=? WHERE id=?", LocalDateTime.now(lima).minusMinutes(10), tarde)
        assertTrue(json.readTree(request("POST", "/api/alumno/simulacros-practica/$tarde/entregar", 2, """{"respuestas":{}}""").body())
            .get("fueraDeTiempo").asBoolean())
        assertEquals(400, request("POST", "/api/alumno/simulacros-practica", 2, """{"cantidad":0}""").statusCode())
    }

    @Test fun `HU 59 duda con foto valida el archivo y solo la ven alumno y docente`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 0, 0, 0, 13)
        val campos = mapOf("docenteId" to "1", "seccionId" to "1", "tema" to "Álgebra", "texto" to "No entiendo este paso")
        val r = multipart("/api/alumno/dudas/foto", 2, campos, "foto", "duda.png", "image/png", png)
        assertEquals(201, r.statusCode(), String(r.body()))
        val id = json.readTree(r.body()).get("id").asLong()
        val propia = get("/api/alumno/dudas/$id/foto", 2)
        assertEquals(200, propia.statusCode())
        assertEquals("image/png", propia.headers().firstValue("Content-Type").orElse(""))
        assertArrayEquals(png, propia.body())
        assertEquals(404, get("/api/alumno/dudas/$id/foto", 4).statusCode())
        assertEquals(200, get("/api/docente/dudas/$id/foto", 1).statusCode())
        assertEquals(403, get("/api/docente/dudas/$id/foto", 5).statusCode())
        assertEquals(415, multipart("/api/alumno/dudas/foto", 2, campos, "foto", "falsa.jpg", "image/jpeg", "texto".toByteArray()).statusCode())
    }
}
