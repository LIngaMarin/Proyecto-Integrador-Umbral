package com.umbral.umbral_backend.service

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.springframework.stereotype.Component
import java.awt.Color
import java.io.ByteArrayOutputStream

@Component
class PlantillaPracticaPdf {
    fun generar(resultado: EstadoTanda): ByteArray = PDDocument().use { doc ->
        doc.documentInformation.title = "UMBRAL - Solucionario de la práctica ${resultado.id}"
        doc.documentInformation.author = "UMBRAL"
        val dibujo = PlantillaRendimientoPdf.Dibujo(doc, Color(16,27,59))
        val correctas = checkNotNull(resultado.correctas)
        val nivel = when (resultado.dificultad) {
            "FACIL" -> "Fácil"
            "DIFICIL" -> "Difícil"
            else -> "Intermedio"
        }
        try {
            dibujo.pagina()
            dibujo.texto("Solucionario de la práctica", 22f, true)
            dibujo.texto("${resultado.curso}  /  $nivel  /  Práctica ${resultado.id}", 12f)
            dibujo.texto("Tiempo: ${resultado.segundosTranscurridos / 60} min ${resultado.segundosTranscurridos % 60} s")
            dibujo.distribucion(correctas, resultado.revision.size - correctas)
            resultado.revision.forEachIndexed { indice, pregunta ->
                dibujo.pregunta(indice + 1, pregunta)
            }
        } finally {
            dibujo.cerrar()
        }
        for (i in 0 until doc.numberOfPages) {
            PDPageContentStream(doc, doc.getPage(i), PDPageContentStream.AppendMode.APPEND, true, true).use { out ->
                out.beginText()
                out.setFont(dibujo.normal, 9f)
                out.setNonStrokingColor(Color(78,92,124))
                out.newLineAtOffset(40f, 28f)
                out.showText("UMBRAL  /  Solucionario de admisión")
                out.newLineAtOffset(410f, 0f)
                out.showText("Página ${i+1} de ${doc.numberOfPages}")
                out.endText()
            }
        }
        ByteArrayOutputStream().use { salida -> doc.save(salida); salida.toByteArray() }
    }
}
