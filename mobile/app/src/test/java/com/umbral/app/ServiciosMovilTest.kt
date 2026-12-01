package com.umbral.app

import com.umbral.app.data.demo.ServiciosMovilDemo
import com.umbral.app.domain.ErrorUmbral
import com.umbral.app.ui.alumno.MarcarAsistenciaViewModel
import com.umbral.app.ui.alumno.MisDudasViewModel
import com.umbral.app.ui.alumno.SimulacroCronometroViewModel
import com.umbral.app.ui.common.mensajeQr
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** HU 49, 59, 60 y 62 con la implementación demo (sin servidor). */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiciosMovilTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun simulacroCorrigeAlEntregar() = runTest {
        val vm = SimulacroCronometroViewModel(ServiciosMovilDemo())
        vm.elegirCantidad(5)
        vm.empezar()
        runCurrent()
        val sim = vm.estado.value.simulacro
        assertNotNull(sim)
        assertEquals(5, sim!!.preguntas.size)
        assertEquals("20:00", vm.estado.value.reloj)
        vm.responder(sim.preguntas[0].id, sim.preguntas[0].opciones[0])
        vm.entregar()
        runCurrent()
        val r = vm.estado.value.resultado
        assertNotNull(r)
        assertEquals(5, r!!.total)
        assertFalse(vm.estado.value.enCurso)
    }

    @Test
    fun simulacroSeEntregaSoloAlAcabarseElTiempo() = runTest {
        val vm = SimulacroCronometroViewModel(ServiciosMovilDemo())
        vm.elegirMinutos(10)
        vm.empezar()
        runCurrent()
        advanceTimeBy(5 * 60_000L + 1)
        runCurrent()
        assertNull(vm.estado.value.resultado)
        assertEquals("05:00", vm.estado.value.reloj)
        advanceTimeBy(5 * 60_000L + 1_000)
        runCurrent()
        assertNotNull(vm.estado.value.resultado)
    }

    @Test
    fun qrConfirmaUnaVezYExplicaLosErrores() = runTest {
        val vm = MarcarAsistenciaViewModel(ServiciosMovilDemo())
        vm.registrar("codigo-falso")
        advanceUntilIdle()
        assertTrue(vm.estado.value.error!!.contains("no es válido"))
        vm.registrar("UMB1.1.123.firma")
        advanceUntilIdle()
        assertFalse(vm.estado.value.confirmacion!!.yaRegistrada)
        vm.registrar("UMB1.1.124.firma")
        advanceUntilIdle()
        assertTrue(vm.estado.value.confirmacion!!.yaRegistrada)
        assertEquals(1, vm.estado.value.historial.size)
        assertTrue(mensajeQr(ErrorUmbral.Servidor(410)).contains("venció"))
        assertTrue(mensajeQr(ErrorUmbral.Servidor(409)).contains("cerró"))
    }

    @Test
    fun dudaNuevaQuedaPendiente() = runTest {
        val vm = MisDudasViewModel(ServiciosMovilDemo())
        advanceUntilIdle()
        val antes = vm.estado.value.dudas.size
        vm.abrirFormulario(true)
        assertFalse(vm.estado.value.puedeEnviar)
        vm.cambiarTema("Porcentajes")
        vm.cambiarTexto("¿Cómo saco el 15 %?")
        vm.ponerFoto(byteArrayOf(1, 2, 3))
        vm.enviar()
        advanceUntilIdle()
        val estado = vm.estado.value
        assertEquals(antes + 1, estado.dudas.size)
        assertFalse(estado.dudas.first().respondida)
        assertFalse(estado.formulario)
        assertEquals("Duda enviada a tu docente", estado.aviso)
    }
}
