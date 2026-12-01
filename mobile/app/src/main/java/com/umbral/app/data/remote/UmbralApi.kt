package com.umbral.app.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints de la API REST de Spring Boot (ver README: "Contrato de la API").
 * Todas las rutas, salvo el login, necesitan el encabezado Authorization: Bearer <token>,
 * que agrega TokenInterceptor. El backend sabe quien es el usuario por ese token.
 * Las rutas no empiezan con "/" para no reemplazar el camino de la URL base.
 */
interface UmbralApi {

    @POST("api/auth/login")
    suspend fun login(@Body cuerpo: LoginRequest): LoginResponse

    @GET("api/cuenta")
    suspend fun cuenta(): CuentaDto

    @PUT("api/cuenta/contacto")
    suspend fun actualizarContacto(@Body datos: ContactoDto)

    // Web y Android leen y mutan la misma práctica persistida del alumno.
    @GET("api/alumno/tandas/cursos")
    suspend fun cursosPractica(): List<CursoTandaDto>

    @GET("api/alumno/tandas/actual")
    suspend fun practicaActiva(): TandaActivaDto

    @POST("api/alumno/tandas")
    suspend fun iniciarTanda(@Body solicitud: IniciarTandaDto): EstadoTandaDto

    @PUT("api/alumno/tandas/{id}/cerrar")
    suspend fun cerrarTanda(@Path("id") id: Long)

    @POST("api/alumno/tandas/{id}/respuestas")
    suspend fun responderTanda(@Path("id") id: Long, @Body solicitud: ResponderTandaDto): EstadoTandaDto

    @GET("api/practicas/preguntas/{id}/solucionario")
    suspend fun solucionTanda(@Path("id") id: Long): SolucionTandaDto

    @GET("api/alumno/simulacros")
    suspend fun simulacrosAlumno(@Query("hasta") hasta: String): List<SimulacroAlumnoDto>

    @GET("api/alumno/asistencia")
    suspend fun asistenciaAlumno(): List<AsistenciaAlumnoDto>

    @GET("api/docente/actividad-practicas")
    suspend fun actividadPracticas(@Query("semana") semana: String?): List<ActividadPracticaDto>

    @GET("api/apoderado/alumnos/{id}/practicas")
    suspend fun resumenPracticasHijo(@Path("id") id: Int): ResumenPracticasHijoDto

    // ---- Alumno y docente ----
    @GET("api/horario")
    suspend fun horario(): List<ClaseDto>

    // Estas 7 rutas de práctica NO existen en Spring: solo las usa PracticaScreen en modo demo.
    // Con el servidor real la pestaña Práctica usa las tandas (api/alumno/tandas).
    @GET("api/practica/semana")
    suspend fun preguntasSemana(): List<PreguntaDto>

    @GET("api/practica/temas")
    suspend fun temas(): List<String>

    @GET("api/practica/preguntas")
    suspend fun preguntasPorTema(@Query("tema") tema: String): List<PreguntaDto>

    @POST("api/practica/respuestas")
    suspend fun registrarRespuesta(@Body cuerpo: RespuestaRequest): Response<Unit>

    @GET("api/practica/marcas")
    suspend fun marcas(): List<MarcaDto>

    @PUT("api/practica/preguntas/{id}/dificultad")
    suspend fun marcarDificultad(@Path("id") id: Int, @Body cuerpo: DificultadRequest): Response<Unit>

    @PUT("api/practica/preguntas/{id}/favorita")
    suspend fun marcarFavorita(@Path("id") id: Int, @Body cuerpo: FavoritaRequest): Response<Unit>

    @GET("api/alumno/progreso")
    suspend fun progreso(): List<ProgresoCursoDto>

    @GET("api/alumno/temas-debiles")
    suspend fun temasDebiles(): List<TemaDebilDto>

    @GET("api/alumno/comparativo")
    suspend fun comparativo(): ComparativoDto

    // ---- Docente ----
    @GET("api/docente/dudas/grupos")
    suspend fun gruposDudas(): List<GrupoDudasDto>

    @GET("api/docente/dudas/grupos/{id}")
    suspend fun dudasDelGrupo(@Path("id") grupoId: Int): List<DudaGrupoDto>

    @GET("api/docente/dudas/grupos/{id}/respuestas")
    suspend fun respuestasDelGrupo(@Path("id") grupoId: Int): List<RespuestaGrupoDto>

    @POST("api/docente/dudas/grupos/{id}/respuestas")
    suspend fun responderGrupo(@Path("id") grupoId: Int, @Body cuerpo: ResponderGrupoRequest): Response<Unit>

    @GET("api/docente/alumnos")
    suspend fun alumnosSeccion(): List<AlumnoSeccionDto>

    // ---- Apoderado ----
    @GET("api/apoderado/hijos")
    suspend fun hijos(): List<HijoDto>

    @GET("api/apoderado/alumnos/{id}/horario")
    suspend fun horarioHijo(@Path("id") hijoId: Int): List<ClaseDto>

    @GET("api/apoderado/hijos/{id}/asistencia")
    suspend fun asistenciaHijo(@Path("id") hijoId: Int): List<RegistroAsistenciaDto>

    @GET("api/apoderado/hijos/{id}/resultados")
    suspend fun resultadosHijo(@Path("id") hijoId: Int): List<ResultadoSimulacroDto>

    @GET("api/apoderado/alumnos/{id}/simulacros")
    suspend fun simulacrosProgramados(@Path("id") hijoId: Int): List<SimulacroProgramadoDto>

    @GET("api/apoderado/alumnos/{id}/notificaciones")
    suspend fun notificacionesHijo(@Path("id") hijoId: Int): List<NotificacionDto>
}
