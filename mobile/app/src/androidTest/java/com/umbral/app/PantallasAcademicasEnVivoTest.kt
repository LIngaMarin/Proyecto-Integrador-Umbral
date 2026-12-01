package com.umbral.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.umbral.app.data.remote.ApiUmbral
import com.umbral.app.data.remote.LoginRequest
import com.umbral.app.data.remote.UmbralApi
import com.umbral.app.data.remote.aDominio
import com.umbral.app.ui.alumno.CursosAlumnoScreen
import com.umbral.app.ui.alumno.HorarioContenido
import com.umbral.app.ui.alumno.TandaScreen
import com.umbral.app.ui.alumno.TandaViewModel
import com.umbral.app.ui.common.AsistenciaPorCurso
import com.umbral.app.ui.theme.UmbralTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PantallasAcademicasEnVivoTest {
    @get:Rule val compose = createComposeRule()

    private fun autenticar(cuenta: String = "diego.quispe"): UmbralApi {
        val args = InstrumentationRegistry.getArguments()
        val clave = args.getString("demo")
        assumeTrue("Requiere la academia local de demostración", clave != null)
        val servidor = args.getString("api") ?: BuildConfig.API_URL
        var token: String? = null
        val api = ApiUmbral.crear(servidor, { token }, false)
        token = runBlocking { api.login(LoginRequest("$cuenta@demo.umbral.pe", requireNotNull(clave), "ANDROID")).token }
        return api
    }

    @Test
    fun practicaAbreTarjetaEligeNivelEIniciaLaRonda() {
        val api = autenticar("renzo.gutierrez")
        assumeTrue("La cuenta de prueba debe estar sin una ronda activa", runBlocking { api.practicaActiva().practica == null })
        val vm = TandaViewModel(api) {}
        compose.setContent { UmbralTheme { TandaScreen(vm) } }
        compose.waitUntil(20000) { compose.onAllNodesWithText("Biología").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Selecciona un curso").assertDoesNotExist()
        compose.onNodeWithText("Biología").performClick()
        compose.onNodeWithText("Nivel · Fácil").performScrollTo().performClick()
        compose.onNodeWithText("Intermedio").performClick()
        compose.onNodeWithText("Nivel · Intermedio").assertExists()
        try {
            compose.onNodeWithText("Iniciar práctica").performScrollTo().performClick()
            compose.waitUntil(20000) {
                compose.onAllNodesWithText("Pregunta 1 de 10").fetchSemanticsNodes().isNotEmpty()
            }
            val ronda = runBlocking { requireNotNull(api.practicaActiva().practica) }
            assertEquals("Biología", ronda.curso)
            assertEquals("INTERMEDIO", ronda.dificultad)
        } finally {
            runBlocking {
                api.practicaActiva().practica?.takeIf {
                    it.curso == "Biología" && it.dificultad == "INTERMEDIO" && it.respondidas == 0
                }?.let { api.cerrarTanda(it.id) }
            }
        }
    }

    @Test
    fun catalogoMuestraDiezCursosYAbreDocenteYSeccion() {
        val api = autenticar()
        val cursos = runBlocking { api.cursosPractica() }
        assertEquals(10, cursos.size)
        compose.setContent { UmbralTheme(darkTheme = true) { CursosAlumnoScreen({}, api) {} } }
        compose.waitUntil(20000) { compose.onAllNodesWithText(cursos.first().nombre).fetchSemanticsNodes().isNotEmpty() }
        val listado = compose.onNodeWithTag("catalogo-cursos")
        cursos.forEachIndexed { indice, curso ->
            listado.performScrollToIndex(indice + 1)
            compose.onNodeWithText(curso.nombre).assertIsDisplayed()
        }
        listado.performScrollToIndex(cursos.indexOfFirst { it.nombre == "Química" } + 1)
        compose.onNodeWithText("Química").performClick()
        compose.onNodeWithText("Sección A").assertExists()
        compose.onNodeWithText("Jorge Salazar").assertExists()
        compose.onNodeWithText("Ir a practicar", substring = true).assertExists()
    }

    @Test
    fun asistenciaSeAbreSoloAlTocarElCurso() {
        val api = autenticar()
        val cursos = runBlocking { api.cursosPractica() }
        val registros = runBlocking { api.asistenciaClases() }
        assertEquals(cursos.map { it.id }.toSet(), registros.map { it.cursoId }.toSet())
        compose.setContent {
            UmbralTheme(darkTheme = true) {
                Column(Modifier.verticalScroll(rememberScrollState())) { AsistenciaPorCurso(cursos, registros) }
            }
        }
        cursos.forEach { compose.onNodeWithText(it.nombre).assertExists() }
        compose.onNodeWithText("Presente").assertDoesNotExist()
        compose.onNodeWithText("Ausente").assertDoesNotExist()
        compose.onNodeWithText("Química").performScrollTo().performClick()
        compose.onNodeWithText("5 presentes · 5 ausencias").assertExists()
        assertEquals(5, compose.onAllNodesWithText("Presente").fetchSemanticsNodes().size)
        assertEquals(5, compose.onAllNodesWithText("Ausente").fetchSemanticsNodes().size)
        compose.onNodeWithText("Verificación", substring = true).assertDoesNotExist()
    }

    @Test
    fun horarioDistingueLasSeccionesYAbreElDetalleDeClase() {
        val clases = runBlocking { autenticar().horario() }.map { it.aDominio() }
        val seccionB = runBlocking { autenticar("renzo.gutierrez").horario() }.map { it.aDominio() }
        assertEquals(setOf("A"), clases.map { it.seccion }.toSet())
        assertEquals(setOf("B"), seccionB.map { it.seccion }.toSet())
        assertTrue(clases.any { it.curso == "Física" && it.dia == 2 && it.horaInicio == "16:20" })
        assertTrue(seccionB.any { it.curso == "Física" && it.dia == 1 && it.horaInicio == "17:15" })
        assertTrue(clases.map { it.id }.toSet().intersect(seccionB.map { it.id }.toSet()).isEmpty())
        compose.setContent {
            UmbralTheme(darkTheme = true) { HorarioContenido(clases, false, null, {}) }
        }
        val bloque = compose.onNodeWithContentDescription("Matemática, Lunes, 08:00 – 10:00")
        bloque.assertIsDisplayed()
        bloque.performClick()
        compose.onNodeWithText("Profesor: Carlos Ramírez").assertIsDisplayed()
        compose.onNodeWithText("Sección: A").assertIsDisplayed()
    }
}
