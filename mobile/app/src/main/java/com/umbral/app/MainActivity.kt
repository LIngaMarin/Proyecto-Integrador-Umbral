package com.umbral.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import com.umbral.app.ui.navegacion.UmbralApp
import com.umbral.app.ui.theme.UmbralTheme

/**
 * Unica Activity. Ya no crea el repositorio: las dependencias viven en AppContainer
 * (UmbralApplication) y la navegacion en UmbralApp.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = (application as UmbralApplication).container
        setContent {
            val tema by app.tema.collectAsStateWithLifecycle()
            LaunchedEffect(app) {
                app.sesion.sesion.collectLatest { sesion ->
                    if (sesion != null) {
                        try {
                            app.tema.value = app.api.cuenta().perfil.tema_campus
                        } catch (cancelada: CancellationException) {
                            throw cancelada
                        } catch (_: Exception) {
                            // La sesión sigue mostrando el tema actual si no hay conexión.
                        }
                    } else app.tema.value = "claro"
                }
            }
            UmbralTheme(darkTheme = tema == "oscuro") {
                UmbralApp()
            }
        }
    }
}
