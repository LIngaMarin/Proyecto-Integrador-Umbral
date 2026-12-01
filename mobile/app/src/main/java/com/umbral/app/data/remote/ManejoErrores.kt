package com.umbral.app.data.remote

import com.umbral.app.domain.ErrorUmbral
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Igual que UmbralRepositoryRemote.llamar: convierte cualquier falla de red en ErrorUmbral. */
suspend fun <T> conErrores(alExpirarSesion: suspend () -> Unit, bloque: suspend () -> T): Result<T> =
    try {
        Result.success(bloque())
    } catch (e: CancellationException) {
        throw e
    } catch (e: ErrorUmbral) {
        Result.failure(e)
    } catch (e: IOException) {
        Result.failure(ErrorUmbral.SinConexion())
    } catch (e: HttpException) {
        if (e.code() == 401) {
            alExpirarSesion()
            Result.failure(ErrorUmbral.SesionExpirada())
        } else {
            Result.failure(ErrorUmbral.Servidor(e.code()))
        }
    } catch (e: SerializationException) {
        Result.failure(ErrorUmbral.RespuestaInesperada())
    } catch (e: Exception) {
        Result.failure(e)
    }
