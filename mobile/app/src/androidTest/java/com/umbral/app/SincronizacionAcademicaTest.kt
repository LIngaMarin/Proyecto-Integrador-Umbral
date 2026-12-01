package com.umbral.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.umbral.app.data.remote.ApiUmbral
import com.umbral.app.data.remote.LoginRequest
import com.umbral.app.data.remote.TemaCampusDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SincronizacionAcademicaTest {
    @Test
    fun matriculasFamiliaHistorialYTema() = runBlocking {
        val clave = InstrumentationRegistry.getArguments().getString("demo")
        assumeTrue("Prueba contra la base local compartida", clave != null)
        var token: String? = null
        val api = ApiUmbral.crear(BuildConfig.API_URL, { token }, false)
        suspend fun ingresar(cuenta: String) {
            token = api.login(LoginRequest("$cuenta@demo.umbral.pe", requireNotNull(clave))).token
        }

        ingresar("diego.quispe")
        val cursos = api.cursosPractica().map { it.nombre }.toSet()
        assertEquals(setOf("Matemática", "Física", "Química", "Comunicación", "Biología", "Historia",
            "Geografía", "Economía", "Razonamiento Matemático", "Inglés"), cursos)
        assertEquals(cursos, api.horario().map { it.curso }.toSet())
        assertTrue(api.historialTandas().all { it.total == 10 })
        val horarioDiego = api.horario()
        val asistenciaDiego = api.asistenciaClases()

        ingresar("rosa.mamani")
        val familia = api.cuenta().hijos
        assertEquals(api.hijos().map { it.id }.toSet(), familia.map { it.id }.toSet())
        assertEquals(setOf("Diego Quispe Mamani", "Valeria Torres Rojas"), familia.map { it.nombre }.toSet())
        val diego = familia.first { it.nombre.startsWith("Diego") }.id
        assertEquals(horarioDiego, api.horarioHijo(diego))
        assertEquals(asistenciaDiego, api.asistenciaClasesHijo(diego))

        val anterior = api.cuenta().perfil.tema_campus
        try {
            val nuevo = if (anterior == "oscuro") "claro" else "oscuro"
            api.actualizarTema(TemaCampusDto(nuevo))
            assertEquals(nuevo, api.cuenta().perfil.tema_campus)
        } finally {
            api.actualizarTema(TemaCampusDto(anterior))
        }

        ingresar("carlos.ramirez")
        val alumnos = api.alumnosSeccion()
        assertTrue(alumnos.any { it.nombre == "Diego Quispe Mamani" && it.seccion == "Matemática · A" })
        assertTrue(alumnos.all { it.seccion.startsWith("Matemática ·") })
    }
}
