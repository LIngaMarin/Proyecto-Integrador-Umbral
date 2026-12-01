package com.umbral.app.data.remote

import com.umbral.app.domain.ClaseAbierta
import com.umbral.app.domain.ConfirmacionQr
import com.umbral.app.domain.MiDuda
import com.umbral.app.domain.QrClase
import com.umbral.app.domain.ResultadoCronometrado
import com.umbral.app.domain.SeccionCuenta
import com.umbral.app.domain.ServiciosMovil
import com.umbral.app.domain.SimulacroCronometrado
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** ServiciosMovil contra Spring Boot. */
class ServiciosMovilRemote(
    private val api: UmbralApi,
    private val alExpirarSesion: suspend () -> Unit,
) : ServiciosMovil {
    override val esDemo = false

    private suspend fun <T> llamar(bloque: suspend () -> T) = conErrores(alExpirarSesion, bloque)

    override suspend fun registrarAsistenciaQr(codigo: String): Result<ConfirmacionQr> =
        llamar { api.registrarAsistenciaQr(EscanearQrRequest(codigo.trim())).aDominio() }

    override suspend fun historialQr(): Result<List<ConfirmacionQr>> = llamar { api.historialQr().map { it.aDominio() } }

    override suspend fun clasesAbiertas(): Result<List<ClaseAbierta>> =
        llamar { api.clasesDocente().filter { !it.cerrada }.map { it.aDominio() } }

    override suspend fun seccionesDocente(): Result<List<SeccionCuenta>> =
        llamar { api.cuentaSecciones().secciones.map { it.aDominio() }.distinctBy { it.id } }

    /** Spring pide la hora de fin en hora local (Lima): se calcula aquí sin java.time (minSdk 24). */
    override suspend fun crearClase(seccionId: Long, titulo: String, minutos: Int): Result<ClaseAbierta> = llamar {
        val fin = Calendar.getInstance().apply { add(Calendar.MINUTE, minutos) }.time
        val texto = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(fin)
        api.crearClase(CrearClaseRequest(seccionId, titulo.trim(), texto)).aDominio()
    }

    override suspend fun qrDeClase(claseId: Long): Result<QrClase> = llamar { api.qrClase(claseId).aDominio() }

    override suspend fun armarSimulacro(cantidad: Int, minutos: Int): Result<SimulacroCronometrado> =
        llamar { api.armarSimulacro(ArmarSimulacroRequest(cantidad, minutos)).aDominio() }

    override suspend fun entregarSimulacro(id: Long, respuestas: Map<Long, String>): Result<ResultadoCronometrado> =
        llamar { api.entregarSimulacro(id, EntregarSimulacroRequest(respuestas.mapKeys { it.key.toString() })).aDominio() }

    /** Solo secciones con docente: a él se le envía la duda. */
    override suspend fun seccionesAlumno(): Result<List<SeccionCuenta>> =
        llamar { api.cuentaSecciones().secciones.map { it.aDominio() }.filter { it.docenteId != null } }

    override suspend fun misDudas(): Result<List<MiDuda>> = llamar { api.misDudas().map { it.aDominio() } }

    override suspend fun enviarDuda(seccion: SeccionCuenta, tema: String, texto: String, fotoJpeg: ByteArray?): Result<Unit> =
        llamar {
            val docente = seccion.docenteId ?: error("La sección no tiene docente")
            val respuesta = if (fotoJpeg == null) {
                api.registrarDuda(RegistrarDudaRequest(docente, seccion.id, tema.trim(), texto.trim()))
            } else {
                val plano = "text/plain".toMediaType()
                api.registrarDudaConFoto(
                    docenteId = docente.toString().toRequestBody(plano),
                    seccionId = seccion.id.toString().toRequestBody(plano),
                    tema = tema.trim().toRequestBody(plano),
                    texto = texto.trim().toRequestBody(plano),
                    foto = MultipartBody.Part.createFormData("foto", "duda.jpg", fotoJpeg.toRequestBody("image/jpeg".toMediaType())),
                )
            }
            if (!respuesta.isSuccessful) throw HttpException(respuesta)
        }

    override suspend fun respuestaDeDuda(id: Long): Result<String> = llamar { api.respuestaDuda(id).texto }
}
