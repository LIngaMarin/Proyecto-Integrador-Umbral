package com.umbral.app

import android.content.Context
import com.umbral.app.data.local.SesionDataStore
import com.umbral.app.data.remote.ApiUmbral
import com.umbral.app.data.remote.UmbralApi
import com.umbral.app.data.remote.UmbralRepositoryRemote
import com.umbral.app.domain.CuentaDemo
import com.umbral.app.domain.UmbralRepository
import kotlinx.coroutines.flow.MutableStateFlow
import com.umbral.app.data.remote.TemaCampusDto

/**
 * Inyeccion de dependencias manual: aqui se crean UNA sola vez Retrofit, Room,
 * la sesion y el repositorio. Los ViewModels los piden por su Factory;
 * ninguna pantalla crea dependencias.
 *
 * Para pasar de la demo al servidor real: en app/build.gradle.kts poner USAR_DEMO = false.
 */
class AppContainer(private val context: Context) {

    val sesion: SesionDataStore = SesionDataStore(context)

    val tema = MutableStateFlow("claro")

    /** Cuentas para "entrar rapido" en el login. Vacia cuando se usa el servidor real. */
    val cuentasDemo: List<CuentaDemo> = emptyList()

    val api: UmbralApi by lazy {
        ApiUmbral.crear(
            urlBase = BuildConfig.API_URL,
            tokenActual = { sesion.tokenActual },
            depurar = BuildConfig.DEBUG,
        )
    }

    val repositorio: UmbralRepository by lazy {
        UmbralRepositoryRemote(api = api, alExpirarSesion = { cerrarSesion() })
    }

    suspend fun guardarTema(valor: String) {
        api.actualizarTema(TemaCampusDto(valor))
        tema.value = valor
    }

    suspend fun cerrarSesion() {
        sesion.cerrar()
        tema.value = "claro"
    }
}
