package com.umbral.umbral_backend.service

import com.umbral.umbral_backend.dto.ReporteRendimientoDTO
import org.apache.pdfbox.pdmodel.*
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.*
import org.springframework.stereotype.Component
import java.awt.Color
import java.io.ByteArrayOutputStream
import java.time.format.DateTimeFormatter
import java.util.Locale

/** HU41: plantilla académica A4 con identidad UMBRAL, indicadores, tablas y paginación real. */
@Component
class PlantillaRendimientoPdf {
    /** Genera únicamente texto y trazos; el contenido académico nunca se interpreta como HTML o código PDF. */
    fun generar(reporte:ReporteRendimientoDTO):ByteArray = PDDocument().use { doc ->
        doc.documentInformation.title="UMBRAL - Reporte de rendimiento - ${reporte.seccionNombre}"
        doc.documentInformation.author="UMBRAL"
        val dibujo=Dibujo(doc)
        try {
            dibujo.pagina()
            dibujo.texto("Reporte de rendimiento académico",19f,true)
            dibujo.texto("Sección: ${reporte.seccionNombre}",12f,true)
            dibujo.texto("Docente responsable: ${reporte.docenteEmail}")
            dibujo.texto("Generado: ${reporte.generadoEn.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))} (Lima)")
            val seleccionado=reporte.simulacros.firstOrNull{it.id==reporte.simulacroId}
            dibujo.texto("Selección: ${if(reporte.simulacroId==null)"Todos los simulacros" else seleccionado?.nombre ?: "Simulacro #${reporte.simulacroId}"}")
            dibujo.titulo("Resumen académico")
            val r=reporte.resumen
            dibujo.texto("Resultados registrados: ${r.resultados}   |   Alumnos con resultados: ${r.alumnos}")
            dibujo.texto("Promedio por resultado: ${numero(r.promedio)}",12f,true)
            dibujo.texto("Puntaje mínimo: ${numero(r.minimo)}   |   Puntaje máximo: ${numero(r.maximo)}")
            dibujo.titulo("Resultados de simulacros")
            if(reporte.resultados.isEmpty()) dibujo.texto("La sección no tiene resultados registrados para la selección indicada.")
            else dibujo.tabla(listOf("Alumno","Simulacro","Puntaje","Temas por reforzar"),listOf(145f,165f,65f,140f),reporte.resultados.map { fila ->
                val fecha=reporte.simulacros.firstOrNull{it.id==fila.simulacroId}?.fecha?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                listOf(fila.alumno ?: "Alumno #${fila.alumnoId}",
                    (fila.simulacro ?: "Simulacro #${fila.simulacroId}")+(fecha?.let{"\n$it"} ?: ""),
                    numero(fila.puntaje),fila.temasPorReforzar.joinToString(", ").ifEmpty{"Sin errores registrados"})
            })
            dibujo.titulo("Temas que requieren refuerzo")
            if(reporte.temas.isEmpty()) dibujo.texto(if(r.resultados==0)"Sin información de temas para esta selección." else "No hay temas incorrectos registrados en estos resultados.")
            else dibujo.tabla(listOf("Tema","Errores registrados"),listOf(385f,130f),reporte.temas.map{listOf(it.tema,it.cantidadErrores.toString())})
            dibujo.texto("Los indicadores corresponden a los resultados registrados de la selección.",9f)
        } finally { dibujo.cerrar() }
        // Se conoce el total al finalizar las tablas; cada página recibe su número definitivo.
        for(i in 0 until doc.numberOfPages) PDPageContentStream(doc,doc.getPage(i),PDPageContentStream.AppendMode.APPEND,true,true).use { out ->
            out.setNonStrokingColor(Color(72,94,80))
            out.beginText();out.setFont(dibujo.normal,8f);out.newLineAtOffset(40f,28f)
            out.showText("UMBRAL - Coordinación académica");out.endText()
            out.beginText();out.setFont(dibujo.normal,8f);out.newLineAtOffset(454f,28f)
            out.showText("Página ${i+1} de ${doc.numberOfPages}");out.endText()
        }
        ByteArrayOutputStream().use{out->doc.save(out);out.toByteArray()}
    }

    private fun numero(n:Double?)=n?.let{String.format(Locale.ROOT,"%.2f",it)} ?: "Sin datos"

    /** Lleva el cursor vertical y repite encabezados cuando una tabla continúa en otra página. */
    internal class Dibujo(private val doc:PDDocument, private val verde:Color=Color(21,63,53)) {
        val normal=PDType1Font(Standard14Fonts.FontName.HELVETICA)
        private val negrita=PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
        private var out:PDPageContentStream?=null
        private var y=0f
        private val ancho=515f

        fun cerrar(){out?.close();out=null}
        fun pagina(){
            cerrar()
            val page=PDPage(PDRectangle.A4);doc.addPage(page)
            out=PDPageContentStream(doc,page)
            out!!.setNonStrokingColor(verde);out!!.addRect(0f,760f,page.mediaBox.width,82f);out!!.fill()
            val marca = out!!
            marca.setStrokingColor(Color.WHITE); marca.setLineWidth(2f); marca.setLineCapStyle(1)
            marca.moveTo(43f,781f); marca.lineTo(43f,793f)
            marca.curveTo(43f,805f,61f,805f,61f,793f); marca.lineTo(61f,781f); marca.stroke()
            marca.setStrokingColor(Color(255,200,61)); marca.moveTo(40f,778f); marca.lineTo(64f,778f); marca.stroke()
            escribir("UMBRAL",76f,797f,23f,true,Color.WHITE)
            escribir("PREPARACIÓN PREUNIVERSITARIA",76f,778f,8f,false,Color(222,233,214))
            y=730f
        }
        private fun asegurar(alto:Float):Boolean {if(y-alto<55f){pagina();return true};return false}

        /** Conserva español y reemplaza caracteres que Helvetica no puede codificar, sin abortar el documento. */
        private fun seguro(texto:String)=buildString {
            texto.codePoints().forEach{cp ->
                val char=String(Character.toChars(cp))
                append(when {
                    cp == 10 -> "\n"
                    cp in 8320..8329 -> (cp - 8320).toString()
                    cp == 8722 -> "-"
                    cp == 8594 -> " -> "
                    cp == 937 -> " ohm"
                    Character.isISOControl(cp) -> " "
                    else -> try { normal.encode(char); char } catch (_: IllegalArgumentException) { "?" }
                })
            }
        }
        private fun lineas(texto:String,maximo:Float,tamano:Float,bold:Boolean=false):List<String> = buildList {
            val font=if(bold)negrita else normal
            seguro(texto).split('\n').forEach{parte ->
                var actual=""
                parte.forEach{c->
                    if(actual.isNotEmpty() && font.getStringWidth(actual+c)/1000f*tamano>maximo){
                        val espacio=actual.lastIndexOf(' ')
                        if(espacio>0){add(actual.substring(0,espacio));actual=actual.substring(espacio+1)}
                        else {add(actual);actual=""}
                    }
                    actual+=c
                }
                add(actual)
            }
        }
        private fun escribir(texto:String,x:Float,y:Float,size:Float,bold:Boolean=false,color:Color=verde){
            out!!.setNonStrokingColor(color);out!!.beginText();out!!.setFont(if(bold)negrita else normal,size)
            out!!.newLineAtOffset(x,y);out!!.showText(texto);out!!.endText()
        }
        fun texto(texto:String,size:Float=10f,bold:Boolean=false){
            lineas(texto,ancho,size,bold).forEach{linea->asegurar(size+9f);escribir(linea,40f,y,size,bold);y-=size+6f}
            y-=4f
        }
        fun titulo(texto:String){asegurar(60f);y-=14f;this.texto(texto,13f,true)}

        fun pregunta(numero: Int, item: RevisionTanda) {
            val explicacion = item.explicacion ?: "El docente aún no ha publicado una explicación."
            val resaltado = if (item.correcta) Color(18,111,83) else Color(158,48,42)
            val contenido = ancho - 32f
            val enunciado = lineas(item.enunciado, contenido, 11f)
            val marcada = lineas(item.respuesta, contenido - 24f, 10f, true)
            val correcta = lineas(item.respuestaCorrecta, contenido - 24f, 10f, true)
            val desarrollo = lineas(explicacion, contenido, 10f)
            val fondo = Color(248,250,255)
            val borde = Color(215,226,243)
            val altura = 134f + enunciado.size * 16f + (marcada.size + correcta.size) * 14f + desarrollo.size * 15f
            if (altura <= 663f) {
                asegurar(altura + 12f)
                redondeado(40f, y-altura, ancho, altura, 13f, borde)
                redondeado(41f, y-altura+1f, ancho-2f, altura-2f, 12f, fondo)
            }
            y -= 14f
            asegurar(45f)
            redondeado(56f, y-24f, 92f, 24f, 9f, Color(229,237,255))
            escribir("Pregunta $numero",68f,y-15f,11f,true)
            escribir(if (item.correcta) "Correcta" else "Incorrecta",160f,y-15f,9f,true,resaltado)
            y -= 42f
            for (linea in enunciado) {
                asegurar(20f)
                escribir(linea,56f,y,11f,true)
                y -= 16f
            }
            respuesta("RESPUESTA QUE MARCASTE", marcada, contenido,
                if (item.correcta) Color(232,240,255) else Color(255,236,232),
                if (item.correcta) Color(38,71,134) else resaltado)
            respuesta("RESPUESTA CORRECTA", correcta, contenido, Color(223,246,235), Color(18,111,83))
            asegurar(29f)
            escribir("EXPLICACIÓN",56f,y-3f,8f,true,Color(75,92,128))
            y -= 17f
            for (linea in desarrollo) {
                asegurar(15f)
                escribir(linea,56f,y,10f)
                y -= 15f
            }
            y -= 23f
        }

        private fun respuesta(etiqueta: String, partes: List<String>, ancho: Float, fondo: Color, acento: Color) {
            val alto = 26f + partes.size * 14f
            asegurar(alto+7f)
            redondeado(56f, y-alto, ancho, alto, 8f, fondo)
            escribir(etiqueta,68f,y-13f,8f,true,acento)
            partes.forEachIndexed { i, parte -> escribir(parte,68f,y-28f-i*14f,10f,true) }
            y -= alto+7f
        }

        private fun redondeado(x: Float, base: Float, ancho: Float, alto: Float, radio: Float, color: Color) {
            val dibujo = out!!
            val fin = x + ancho
            val tope = base + alto
            val curva = radio * .5523f
            dibujo.setNonStrokingColor(color)
            dibujo.moveTo(x+radio, base); dibujo.lineTo(fin-radio, base)
            dibujo.curveTo(fin-radio+curva,base,fin,base+radio-curva,fin,base+radio)
            dibujo.lineTo(fin,tope-radio)
            dibujo.curveTo(fin,tope-radio+curva,fin-radio+curva,tope,fin-radio,tope)
            dibujo.lineTo(x+radio,tope)
            dibujo.curveTo(x+radio-curva,tope,x,tope-radio+curva,x,tope-radio)
            dibujo.lineTo(x,base+radio)
            dibujo.curveTo(x,base+radio-curva,x+radio-curva,base,x+radio,base)
            dibujo.closePath(); dibujo.fill()
        }

        fun distribucion(correctas: Int, incorrectas: Int) {
            asegurar(52f)
            val correcto = ancho * correctas / (correctas + incorrectas).coerceAtLeast(1)
            val marca = out!!
            if (correcto > 0) {
                marca.setNonStrokingColor(Color(18,111,83)); marca.addRect(40f,y-13f,correcto,13f); marca.fill()
            }
            if (correcto < ancho) {
                marca.setNonStrokingColor(Color(192,62,46)); marca.addRect(40f+correcto,y-13f,ancho-correcto,13f); marca.fill()
            }
            y-=31f
            texto("Aciertos: $correctas     /     Errores: $incorrectas",11f,true)
        }

        fun tabla(cabeceras:List<String>,anchos:List<Float>,filas:List<List<String>>){
            fun encabezado(){
                asegurar(30f)
                out!!.setNonStrokingColor(verde);out!!.addRect(40f,y-25f,ancho,25f);out!!.fill()
                var x=40f
                cabeceras.forEachIndexed{i,c->escribir(c,x+7f,y-16f,8f,true,Color.WHITE);x+=anchos[i]}
                y-=25f
            }
            asegurar(65f);encabezado()
            filas.forEachIndexed{index,fila->
                val columnas=fila.mapIndexed{i,c->lineas(c,anchos[i]-14f,9f)}
                val cantidad=columnas.maxOf{it.size}
                var desde=0
                // Una celda extensa también puede continuar: no se corta ni se pierde texto entre páginas.
                while(desde<cantidad){
                    if(asegurar(40f))encabezado()
                    val disponibles=((y-55f-14f)/12f).toInt().coerceAtLeast(1)
                    val lote=minOf(cantidad-desde,disponibles,30)
                    val alto=lote*12f+14f
                    out!!.setNonStrokingColor(if(index%2==0)Color(242,246,239)else Color.WHITE)
                    out!!.addRect(40f,y-alto,ancho,alto);out!!.fill()
                    var x=40f
                    columnas.forEachIndexed{i,lines->
                        for(j in 0 until lote)lines.getOrNull(desde+j)?.let{escribir(it,x+7f,y-14f-j*12f,9f)}
                        x+=anchos[i]
                    }
                    out!!.setStrokingColor(Color(217,226,214));out!!.setLineWidth(.5f)
                    out!!.moveTo(40f,y-alto);out!!.lineTo(555f,y-alto);out!!.stroke()
                    y-=alto;desde+=lote
                }
            }
            y-=12f
        }
    }
}
