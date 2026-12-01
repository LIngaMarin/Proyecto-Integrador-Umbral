package com.umbral.umbral_backend.service.ia

import org.slf4j.LoggerFactory
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Puerto hacia el modelo de IA. Los servicios lo usan para variantes (HU 19), solucionarios (HU 28)
 * y errores comunes (HU 29); si devuelve null, cada servicio aplica su respaldo sin IA.
 */
interface AsistenteIA {
    /** true solo si hay clave configurada y la IA no está apagada. */
    val disponible: Boolean

    /** Texto generado, o null cuando no hay clave, la IA está apagada o la llamada falla. */
    fun generar(prompt: String, json: Boolean = false): String?
}

/** Respaldo explícito: nunca llama a un servicio externo. Se usa en pruebas y como valor por defecto. */
object SinIA : AsistenteIA {
    override val disponible = false
    override fun generar(prompt: String, json: Boolean): String? = null
}

/**
 * Cliente de Gemini con las mismas variables que Django: GEMINI_API_KEY y GEMINI_MODEL.
 * umbral.ia.enabled=false lo apaga (por ejemplo, en el perfil de pruebas).
 */
@Component
class ClienteGemini(private val env: Environment, private val mapper: ObjectMapper) : AsistenteIA {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    private val clave: String
        get() = env.getProperty("GEMINI_API_KEY", env.getProperty("umbral.gemini.api-key", "")).trim()
    private val modelo: String
        get() = env.getProperty("GEMINI_MODEL", env.getProperty("umbral.gemini.modelo", "gemini-2.5-flash")).trim()

    override val disponible: Boolean
        get() = env.getProperty("umbral.ia.enabled", Boolean::class.java, true) && clave.isNotBlank()

    override fun generar(prompt: String, json: Boolean): String? {
        if (!disponible) return null
        return try {
            val configuracion = mutableMapOf<String, Any>("temperature" to 0.4)
            if (json) configuracion["responseMimeType"] = "application/json"
            val cuerpo = mapper.writeValueAsString(mapOf(
                "contents" to listOf(mapOf("parts" to listOf(mapOf("text" to prompt)))),
                "generationConfig" to configuracion,
            ))
            val solicitud = HttpRequest.newBuilder(
                URI("https://generativelanguage.googleapis.com/v1beta/models/$modelo:generateContent"))
                .timeout(Duration.ofSeconds(40))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", clave)
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build()
            val respuesta = http.send(solicitud, HttpResponse.BodyHandlers.ofString())
            if (respuesta.statusCode() !in 200..299) {
                logger.warn("Gemini respondió con estado {}", respuesta.statusCode())
                return null
            }
            val texto = mapper.readTree(respuesta.body())
                .path("candidates").path(0).path("content").path("parts").path(0).path("text")
            if (texto.isMissingNode || texto.isNull) null else texto.asString().trim().ifEmpty { null }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (e: Exception) {
            // No registra el prompt ni la clave: solo el tipo de error.
            logger.warn("No se pudo consultar a Gemini: {}", e.javaClass.simpleName)
            null
        }
    }
}

/** Quita las cercas ```json ... ``` que a veces agrega el modelo antes de leer el JSON. */
fun limpiarJsonIA(texto: String): String =
    texto.trim().removePrefix("```json").removePrefix("```JSON").removePrefix("```").removeSuffix("```").trim()
