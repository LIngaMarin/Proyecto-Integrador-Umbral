package com.umbral.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.umbral.app.data.remote.ApiUmbral
import com.umbral.app.data.remote.LoginRequest
import com.umbral.app.data.remote.aDominio
import com.umbral.app.domain.Rol
import com.umbral.app.ui.alumno.TandaScreen
import com.umbral.app.ui.alumno.TandaViewModel
import com.umbral.app.ui.theme.UmbralTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContinuidadCampusTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cincoRolesYContinuacionEnLaApp() {
        val args = InstrumentationRegistry.getArguments()
        val clave = args.getString("demo")
        assumeTrue("Prueba de integración con Spring y el Campus levantados", clave != null)
        val id = requireNotNull(args.getString("tanda")).toLong()
        val preguntaId = requireNotNull(args.getString("pregunta")).toLong()
        var token: String? = null
        val api = ApiUmbral.crear(BuildConfig.API_URL, { token }, false)
        val pregunta = runBlocking {
            for ((cuenta, rol) in listOf(
                "administrador.demo" to Rol.ADMIN, "coordinador.demo" to Rol.COORDINADOR,
                "carlos.ramirez" to Rol.DOCENTE, "rosa.mamani" to Rol.APODERADO,
                "renzo.gutierrez" to Rol.ALUMNO,
            )) {
                val correo = "$cuenta@demo.umbral.pe"
                val login = api.login(LoginRequest(correo, requireNotNull(clave)))
                assertEquals(rol, login.usuario.aDominio().rol)
                token = login.token
                assertEquals(correo, api.cuenta().email)
            }
            val ronda = requireNotNull(api.practicaActiva().practica)
            assertEquals(id, ronda.id)
            assertEquals(1, ronda.respondidas)
            val vigente = requireNotNull(ronda.pregunta)
            assertEquals(preguntaId, vigente.id)
            vigente
        }
        val vm = TandaViewModel(api) {}
        compose.setContent { UmbralTheme { TandaScreen(vm) } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Continuar práctica").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Continuar práctica").performClick()
        compose.onNodeWithText(pregunta.enunciado.substringAfterLast("\n\n")).assertExists()
        compose.onNodeWithText("Pregunta 2 de 10").assertExists()
        compose.onNodeWithTag("tanda-opcion-0").performClick()
        compose.onNodeWithText("Guardar y avanzar").performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Pregunta 3 de 10").fetchSemanticsNodes().isNotEmpty() }
    }
}
