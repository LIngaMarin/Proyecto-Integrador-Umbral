package com.umbral.app.data.remote

import retrofit2.Response
import okhttp3.ResponseBody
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

    @PUT("api/cuenta/tema")
    suspend fun actualizarTema(@Body datos: TemaCampusDto)

    // Web y Android leen y mutan la misma práctica persistida del alumno.
    @GET("api/alumno/tandas/cursos")
    suspend fun cursosPractica(): List<CursoTandaDto>

    @GET("api/alumno/tandas/actual")
    suspend fun practicaActiva(): TandaActivaDto

    @GET("api/alumno/tandas/ultimo-resultado")
    suspend fun ultimaPractica(): TandaActivaDto

    @GET("api/alumno/tandas/historial")
    suspend fun historialTandas(): List<RondaHistorialDto>

    @GET("api/alumno/tandas/{id}/solucionario.pdf")
    suspend fun descargarSolucionario(@Path("id") id: Long): ResponseBody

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

    @GET("api/alumno/asistencia/clases")
    suspend fun asistenciaClases(): List<AsistenciaClaseDto>

    @GET("api/apoderado/hijos/{id}/asistencia/clases")
    suspend fun asistenciaClasesHijo(@Path("id") id: Int): List<AsistenciaClaseDto>

    @GET("api/apoderado/hijos/{id}/cursos")
    suspend fun cursosHijo(@Path("id") id: Int): List<CursoTandaDto>

    @GET("api/docente/actividad-practicas")
    suspend fun actividadPracticas(@Query("semana") semana: String?): List<ActividadPracticaDto>

    @GET("api/apoderado/alumnos/{id}/practicas")
    suspend fun resumenPracticasHijo(@Path("id") id: Int): ResumenPracticasHijoDto

    // ---- Alumno y docente ----
    @GET("api/horario")
    suspend fun horario(): List<ClaseDto>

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
    @GET("api/docente/dudas")
    suspend fun dudas(): List<DudaDto>

    @PUT("api/docente/dudas/{id}/respuesta")
    suspend fun responderDuda(@Path("id") id: Int, @Body cuerpo: RespuestaDudaRequest): Response<Unit>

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

    @GET("api/apoderado/avisos")
    suspend fun avisos(): List<AvisoDto>

    @PUT("api/apoderado/avisos/{id}/leido")
    suspend fun marcarAvisoLeido(@Path("id") id: Int): Response<Unit>
}
