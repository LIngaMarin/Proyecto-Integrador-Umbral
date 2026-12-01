package com.umbral.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.umbral.app.data.local.AlumnoSeccionEntity
import com.umbral.app.data.local.AppDatabase
import com.umbral.app.data.local.ClaseDocenteEntity
import com.umbral.app.data.local.ProgresoEntity
import com.umbral.app.data.local.TemaDebilEntity
import com.umbral.app.data.remote.RetrofitClient
import com.umbral.app.data.repository.SimulacroRepository
import com.umbral.app.model.Asistencia
import com.umbral.app.model.Pregunta
import com.umbral.app.ui.screens.attendance.AsistenciaQrScreen
import com.umbral.app.ui.screens.auth.LoginScreen
import com.umbral.app.ui.screens.auth.UserSession
import com.umbral.app.ui.screens.practice.InteractiveExplicacionIaContainer
import com.umbral.app.ui.screens.practice.PracticaSemanalScreen
import com.umbral.app.ui.screens.practice.PraticaTemasScreen
import com.umbral.app.ui.screens.practice.ResolverSimulacroContainer
import com.umbral.app.ui.screens.practice.TemasDebilesScreen
import com.umbral.app.ui.screens.progress.ComparativoAnonimoScreen
import com.umbral.app.ui.screens.progress.ComparativoDesempenoDto
import com.umbral.app.ui.screens.progress.ProgresoSemanalScreen
import com.umbral.app.ui.screens.teacher.HorarioDocenteScreen
import com.umbral.app.ui.screens.teacher.ListaAlumnosSeccionScreen
import com.umbral.app.ui.theme.UmbralTheme
import com.umbral.app.ui.viewmodel.SimulacroViewModel

enum class ScreenOption(val title: String) {
    PRACTICA_SEMANAL("Práctica Semanal"),
    PRATICA_TEMAS("Práctica por Temas"),
    RESOLVER_SIMULACRO("Simulacro"),
    EXPLICACION_IA("Tutor IA"),
    PROGRESO_SEMANAL("Progreso"),
    TEMAS_DEBILES("Temas Débiles"),
    COMPARATIVO_ANONIMO("Comparativo Anónimo"),
    ASISTENCIA_QR("Asistencia QR"),
    HORARIO_DOCENTE("Horario"),
    LISTA_ALUMNOS("Lista Alumnos")
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            UmbralTheme {
                MainInteractiveApp()
            }
        }
    }
}

@Composable
fun MainInteractiveApp() {
    var userSession by remember { mutableStateOf<UserSession?>(null) }

    if (userSession == null) {
        LoginScreen(
            onLoginSuccess = { session ->
                userSession = session
            }
        )
    } else {
        InteractiveAppScreen(
            session = userSession!!,
            onLogout = { userSession = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InteractiveAppScreen(
    session: UserSession,
    onLogout: () -> Unit
) {
    var selectedScreen by remember { mutableStateOf(ScreenOption.PRACTICA_SEMANAL) }
    var temaSeleccionadoFiltro by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = session.nombre.take(1).uppercase(),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = session.nombre,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Rol: ${session.rol.label} • Umbral",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onLogout) {
                            Icon(
                                Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Cerrar Sesión",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedScreen.ordinal,
                    modifier = Modifier.fillMaxWidth(),
                    edgePadding = 12.dp
                ) {
                    ScreenOption.entries.forEach { screen ->
                        Tab(
                            selected = selectedScreen == screen,
                            onClick = { selectedScreen = screen },
                            text = { Text(screen.title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)

        when (selectedScreen) {
            ScreenOption.PRACTICA_SEMANAL -> {
                val preguntasFiltradas = if (temaSeleccionadoFiltro != null) {
                    preguntasEjemplo.filter { it.tema.contains(temaSeleccionadoFiltro!!, ignoreCase = true) }
                        .ifEmpty { preguntasEjemplo }
                } else {
                    preguntasEjemplo
                }

                PracticaSemanalScreen(
                    preguntas = preguntasFiltradas,
                    modifier = modifier
                )
            }

            ScreenOption.PRATICA_TEMAS -> {
                PraticaTemasScreen(
                    temas = temasEjemplo,
                    onTemaSeleccionado = { tema ->
                        temaSeleccionadoFiltro = tema
                        selectedScreen = ScreenOption.PRACTICA_SEMANAL
                    },
                    modifier = modifier
                )
            }

            ScreenOption.RESOLVER_SIMULACRO -> {
                val context = LocalContext.current
                val viewModel = remember {
                    val db = AppDatabase.getDatabase(context)
                    val repo = SimulacroRepository(
                        simulacroDao = db.simulacroDao(),
                        preguntaPracticaDao = db.preguntaPracticaDao(),
                        respuestaTemporalDao = db.respuestaTemporalDao(),
                        apiService = RetrofitClient.simulacroApiService
                    )
                    SimulacroViewModel(repo)
                }

                LaunchedEffect(Unit) {
                    viewModel.cargarSimulacro(1L)
                }

                ResolverSimulacroContainer(
                    viewModel = viewModel,
                    onVolverInicio = { selectedScreen = ScreenOption.PRACTICA_SEMANAL },
                    modifier = modifier
                )
            }

            ScreenOption.EXPLICACION_IA -> {
                InteractiveExplicacionIaContainer(
                    onVolver = { selectedScreen = ScreenOption.PRACTICA_SEMANAL },
                    modifier = modifier
                )
            }

            ScreenOption.PROGRESO_SEMANAL -> {
                ProgresoSemanalScreen(
                    listaProgreso = progresoEjemplo,
                    modifier = modifier
                )
            }

            ScreenOption.TEMAS_DEBILES -> {
                TemasDebilesScreen(
                    temasDebiles = temasDebilesEjemplo,
                    onPracticarTema = { tema ->
                        temaSeleccionadoFiltro = tema
                        selectedScreen = ScreenOption.PRATICA_TEMAS
                    },
                    modifier = modifier
                )
            }

            ScreenOption.COMPARATIVO_ANONIMO -> {
                ComparativoAnonimoScreen(
                    datosComparativos = comparativoEjemplo,
                    modifier = modifier
                )
            }

            ScreenOption.ASISTENCIA_QR -> {
                AsistenciaQrScreen(
                    asistencia = asistenciaEjemplo,
                    modifier = modifier
                )
            }

            ScreenOption.HORARIO_DOCENTE -> {
                HorarioDocenteScreen(
                    clasesHoy = horarioDocenteEjemplo,
                    diaActual = "Jueves",
                    modifier = modifier
                )
            }

            ScreenOption.LISTA_ALUMNOS -> {
                ListaAlumnosSeccionScreen(
                    alumnos = alumnosSeccionEjemplo,
                    nombreSeccion = "Sección A - Álgebra",
                    modifier = modifier
                )
            }
        }
    }
}

// Datos de prueba interactivos
private val preguntasEjemplo = listOf(
    Pregunta(
        id = 1,
        enunciado = "Si 2x + 6 = 14, ¿cuál es el valor de x?",
        opciones = listOf("3", "4", "5", "6"),
        respuestaCorrecta = 1,
        tema = "Álgebra - Ecuaciones"
    ),
    Pregunta(
        id = 2,
        enunciado = "¿Cuál es la suma de los ángulos internos de un triángulo?",
        opciones = listOf("90°", "180°", "270°", "360°"),
        respuestaCorrecta = 1,
        tema = "Geometría - Triángulos"
    ),
    Pregunta(
        id = 3,
        enunciado = "¿Cuánto es sen(30°)?",
        opciones = listOf("0.5", "1", "0.866", "0"),
        respuestaCorrecta = 0,
        tema = "Trigonometría - Razones"
    )
)

private val temasEjemplo = listOf(
    "Álgebra - Ecuaciones",
    "Geometría - Triángulos",
    "Trigonometría - Razones",
    "Aritmética - Razones y Proporciones",
    "Física - Cinemática"
)

private val progresoEjemplo = listOf(
    ProgresoEntity(1, "Semana 1", "Álgebra", 5, 5, "Completado"),
    ProgresoEntity(2, "Semana 2", "Geometría", 3, 5, "En curso"),
    ProgresoEntity(3, "Semana 3", "Trigonometría", 0, 5, "Pendiente")
)

private val temasDebilesEjemplo = listOf(
    TemaDebilEntity(
        id = 1,
        simulacroId = 1,
        tema = "Trigonometría - Identidades",
        porcentajeAcierto = 20f,
        preguntasIncorrectas = 4,
        preguntasTotales = 5,
        recomendacion = "Repasa las fórmulas de simplificación trigonométrica."
    ),
    TemaDebilEntity(
        id = 2,
        simulacroId = 1,
        tema = "Física - Dinámica",
        porcentajeAcierto = 40f,
        preguntasIncorrectas = 3,
        preguntasTotales = 5,
        recomendacion = "Refuerza la segunda Ley de Newton y diagramas de cuerpo libre."
    )
)

private val comparativoEjemplo = ComparativoDesempenoDto(
    miPuntajePromedio = 16.5f,
    promedioSeccion = 13.8f,
    mejorPuntajeSeccion = 19.5f,
    percentilAlumno = 88,
    totalAlumnosAnonimos = 35
)

private val asistenciaEjemplo = Asistencia(
    id = 1,
    alumnoNombre = "Juan Pérez",
    sede = "Sede Central",
    fechaHora = "15/10/2026 08:30 AM",
    estado = "Puntual",
    qrValidoHasta = "15/10/2026 09:00 AM"
)

private val horarioDocenteEjemplo = listOf(
    ClaseDocenteEntity(1, "Matemática I", "Aula 302", "08:00 AM", "10:00 AM", "Jueves"),
    ClaseDocenteEntity(2, "Álgebra Avanzada", "Aula 104", "10:30 AM", "12:30 PM", "Jueves")
)

private val alumnosSeccionEjemplo = listOf(
    AlumnoSeccionEntity(1, "SEC-A1", "Carlos Mendoza", "ALU-001"),
    AlumnoSeccionEntity(2, "SEC-A1", "María Flores", "ALU-002"),
    AlumnoSeccionEntity(3, "SEC-A1", "Luis Quispe", "ALU-003")
)

@Preview(showBackground = true)
@Composable
fun MainInteractiveAppPreview() {
    UmbralTheme {
        MainInteractiveApp()
    }
}
