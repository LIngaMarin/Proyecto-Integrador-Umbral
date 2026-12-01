package com.umbral.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

/** Archivo temporal en la caché privada donde la cámara guarda la foto de la duda. */
fun uriParaFoto(context: Context): Uri {
    val carpeta = File(context.cacheDir, "fotos").apply { mkdirs() }
    val archivo = File(carpeta, "duda.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.archivos", archivo)
}

/**
 * Reduce la foto a un máximo de 1600 px y la comprime en JPEG por debajo de 2 MB,
 * el límite que acepta Spring (HU 59). Devuelve null si no se pudo leer.
 */
fun comprimirFoto(context: Context, uri: Uri, maxLado: Int = 1600, maxBytes: Int = 2 * 1024 * 1024): ByteArray? = try {
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
    var muestra = 1
    while (limites.outWidth / muestra > maxLado * 2 || limites.outHeight / muestra > maxLado * 2) muestra *= 2
    val original = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
    } ?: throw IllegalStateException("Sin imagen")
    val escala = minOf(1f, maxLado.toFloat() / maxOf(original.width, original.height))
    val foto = if (escala < 1f) Bitmap.createScaledBitmap(original, (original.width * escala).toInt(),
        (original.height * escala).toInt(), true) else original
    var calidad = 85
    var bytes: ByteArray
    do {
        bytes = ByteArrayOutputStream().also { foto.compress(Bitmap.CompressFormat.JPEG, calidad, it) }.toByteArray()
        calidad -= 15
    } while (bytes.size > maxBytes && calidad > 20)
    if (bytes.size > maxBytes) null else bytes
} catch (e: Exception) {
    null
}
