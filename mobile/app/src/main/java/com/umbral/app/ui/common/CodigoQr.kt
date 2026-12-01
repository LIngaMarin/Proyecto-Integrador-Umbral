package com.umbral.app.ui.common

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.umbral.app.domain.ErrorUmbral

/** Dibuja el texto como QR (tinta sobre blanco) para que el alumno lo escanee. */
fun generarQr(texto: String, tamano: Int = 720): ImageBitmap {
    val matriz = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, tamano, tamano, mapOf(EncodeHintType.MARGIN to 1))
    val pixeles = IntArray(tamano * tamano) { i ->
        if (matriz.get(i % tamano, i / tamano)) 0xFF101B3B.toInt() else 0xFFFFFFFF.toInt()
    }
    return Bitmap.createBitmap(pixeles, tamano, tamano, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Mensajes de la HU 62: qué pasó con el QR, en palabras del alumno. */
fun mensajeQr(e: Throwable): String = when ((e as? ErrorUmbral.Servidor)?.codigo) {
    400 -> "El código no es válido. Escanéalo otra vez."
    403 -> "No estás matriculado en la sección de esta clase."
    404 -> "La clase no existe."
    409 -> "La clase ya se cerró: el docente ya no recibe asistencias."
    410 -> "El código QR venció. Pide al docente que lo muestre de nuevo."
    else -> mensajeDe(e)
}
