package com.umbral.app.ui.apoderado

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.umbral.app.BuildConfig
import com.umbral.app.domain.Hijo
import com.umbral.app.domain.Usuario
import com.umbral.app.ui.common.CuentaScreen
import com.umbral.app.ui.common.ErrorConReintento
import com.umbral.app.ui.common.PantallaCarga
import com.umbral.app.ui.navegacion.ContenedorConPestanas
import com.umbral.app.ui.navegacion.Pestana
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Tinta

private val PESTANAS_APODERADO = listOf(
    Pestana("hijos", "👨‍👩‍👧", "Mis hijos"),
    Pestana("avisos", "🔔", "Avisos"),
    Pestana("simulacros", "📅", "Simulacros"),
)

/**
 * Contenedor del apoderado. Los hijos y el hijo elegido viven en ApoderadoViewModel
 * (compartido por las pestañas), ya no en la pantalla.
 */
@Composable
fun ApoderadoRoot(usuario: Usuario, onSalir: () -> Unit) {
    val vm: ApoderadoViewModel = viewModel(factory = ApoderadoViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()
    val nav = rememberNavController()

    val pestanas = if (BuildConfig.USAR_DEMO) PESTANAS_APODERADO
        else PESTANAS_APODERADO + listOf(Pestana("practicas", "📈", "Prácticas"), Pestana("horario", "📆", "Horario"))
    ContenedorConPestanas(nav, pestanas) { mod ->
        val error = estado.error
        when {
            estado.cargando && estado.hijos.isEmpty() -> PantallaCarga(mod)
            error != null && estado.hijos.isEmpty() -> Box(mod.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                ErrorConReintento(error, onReintentar = { vm.cargarHijos() })
            }
            else -> NavHost(navController = nav, startDestination = "hijos", modifier = mod) {
                composable("hijos") {
                    MisHijosScreen(
                        nombre = usuario.nombre,
                        hijos = estado.hijos,
                        hijoId = estado.hijoId,
                        onElegirHijo = vm::elegirHijo,
                        onSalir = onSalir,
                        onCuenta = if (BuildConfig.USAR_DEMO) null else ({ nav.navigate("cuenta") }),
                    )
                }
                composable("avisos") { AvisosScreen() }
                if (!BuildConfig.USAR_DEMO) composable("cuenta") { CuentaScreen { nav.popBackStack() } }
                if (!BuildConfig.USAR_DEMO) composable("practicas") {
                    PracticasHijoScreen(estado.hijos, estado.hijoId, vm::elegirHijo)
                }
                if (!BuildConfig.USAR_DEMO) composable("horario") {
                    HorarioHijoScreen(estado.hijos, estado.hijoId, vm::elegirHijo)
                }
                composable("simulacros") {
                    SimulacrosScreen(
                        hijos = estado.hijos,
                        hijoId = estado.hijoId,
                        onElegirHijo = vm::elegirHijo,
                    )
                }
            }
        }
    }
}

/** Fila para elegir hijo. El elegido va en azul marino con una marca amarilla; los demás, en blanco. */
@Composable
fun SelectorHijos(
    hijos: List<Hijo>,
    hijoId: Int,
    onElegir: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(hijos, key = { it.id }) { h ->
            val elegido = h.id == hijoId
            if (elegido) {
                Button(
                    onClick = { onElegir(h.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = Tinta, contentColor = Color.White),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "Seleccionado", tint = Luz, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(h.nombre, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { onElegir(h.id) },
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Tinta),
                ) { Text(h.nombre) }
            }
        }
    }
}
