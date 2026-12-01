from django.db import models
from django.db.models.functions import Now


class Pregunta(models.Model):
    enunciado = models.TextField(null=True)
    tema = models.CharField(max_length=255, null=True)
    dificultad = models.CharField(max_length=255, null=True)
    respuesta_correcta = models.CharField(max_length=255, null=True)
    estado = models.CharField(max_length=255, null=True, default='PENDIENTE')
    motivo_rechazo = models.CharField(max_length=255, null=True, blank=True)
    docente_id = models.BigIntegerField()
    fecha_creacion = models.DateTimeField(db_default=Now())

    class Meta:
        db_table = 'preguntas'
        indexes = [models.Index(fields=['estado', 'tema', 'dificultad'], name='idx_preguntas_practica')]


class PreguntaOpcion(models.Model):
    pregunta = models.ForeignKey(Pregunta, on_delete=models.DO_NOTHING)
    opciones = models.CharField(max_length=255, null=True)

    class Meta:
        db_table = 'pregunta_opciones'


class Solucionario(models.Model):
    pregunta = models.OneToOneField(Pregunta, on_delete=models.DO_NOTHING)
    paso_a_paso = models.TextField()
    explicacion_errores_comunes = models.TextField(null=True, blank=True)
    estado = models.CharField(max_length=32, default='BORRADOR')

    class Meta:
        db_table = 'solucionarios'


class ResultadoSimulacro(models.Model):
    simulacro_id = models.BigIntegerField()
    alumno_id = models.BigIntegerField()
    seccion_id = models.BigIntegerField()
    puntaje = models.FloatField()
    temas_incorrectos_json = models.TextField()

    class Meta:
        db_table = 'resultados_simulacro'
        indexes = [models.Index(fields=['seccion_id'], name='idx_resultados_simulacro_secc')]


class RespuestaPractica(models.Model):
    pregunta = models.ForeignKey(Pregunta, on_delete=models.DO_NOTHING)
    alumno_id = models.BigIntegerField()
    respuesta = models.CharField(max_length=255)
    correcta = models.BooleanField()
    fecha = models.DateTimeField(db_default=Now())

    class Meta:
        db_table = 'respuestas_practica'
        indexes = [models.Index(fields=['alumno_id', 'pregunta'], name='idx_respuestas_alumno_pregunta')]


class GrupoDudas(models.Model):
    clave = models.CharField(max_length=64, unique=True)
    docente_id = models.BigIntegerField()
    seccion_id = models.BigIntegerField()
    tema = models.CharField(max_length=255)
    pregunta = models.ForeignKey(Pregunta, on_delete=models.DO_NOTHING, null=True, blank=True)

    class Meta:
        db_table = 'grupos_dudas'
        indexes = [models.Index(fields=['docente_id', 'seccion_id'], name='idx_grupos_docente')]


class RespuestaGrupo(models.Model):
    grupo = models.ForeignKey(GrupoDudas, on_delete=models.DO_NOTHING)
    docente_id = models.BigIntegerField()
    texto = models.CharField(max_length=10000)
    fecha = models.DateTimeField(db_default=Now())

    class Meta:
        db_table = 'respuestas_grupo'


class Duda(models.Model):
    grupo = models.ForeignKey(GrupoDudas, on_delete=models.DO_NOTHING)
    alumno_id = models.BigIntegerField()
    texto = models.CharField(max_length=4000)
    estado = models.CharField(max_length=20, db_default='PENDIENTE')
    respuesta = models.ForeignKey(RespuestaGrupo, on_delete=models.DO_NOTHING, null=True, blank=True)
    fecha = models.DateTimeField(db_default=Now())

    class Meta:
        db_table = 'dudas'
        indexes = [models.Index(fields=['alumno_id', 'estado'], name='idx_dudas_alumno_estado')]
        constraints = [
            models.CheckConstraint(condition=models.Q(estado__in=['PENDIENTE', 'RESUELTA']), name='ck_dudas_estado'),
        ]


class HistorialDuda(models.Model):
    duda = models.ForeignKey(Duda, on_delete=models.DO_NOTHING)
    actor_id = models.BigIntegerField()
    rol = models.CharField(max_length=20)
    evento = models.CharField(max_length=32)
    fecha = models.DateTimeField(db_default=Now())

    class Meta:
        db_table = 'historial_dudas'
        indexes = [models.Index(fields=['duda', 'fecha'], name='idx_historial_duda')]


class ResumenSemanal(models.Model):
    docente_id = models.BigIntegerField()
    semana_inicio = models.DateField()
    destinatario = models.CharField(max_length=254)
    asunto = models.CharField(max_length=255)
    cuerpo = models.TextField()
    estado = models.CharField(max_length=20, default='PENDIENTE')
    intentos = models.IntegerField(db_default=0)
    ultimo_error = models.CharField(max_length=255, null=True, blank=True)
    creado = models.DateTimeField(db_default=Now())
    enviado = models.DateTimeField(null=True, blank=True)

    class Meta:
        db_table = 'resumenes_semanales'
        indexes = [models.Index(fields=['estado', 'intentos'], name='idx_resumenes_pendientes')]
        constraints = [
            models.UniqueConstraint(fields=['docente_id', 'semana_inicio'], name='uq_resumen_docente_semana'),
        ]


class TandaPractica(models.Model):
    alumno_id = models.BigIntegerField()
    alumno_activo = models.BigIntegerField(null=True, unique=True)
    curso_id = models.BigIntegerField()
    curso_nombre = models.CharField(max_length=150)
    dificultad = models.CharField(max_length=32)
    fecha_inicio = models.DateTimeField(db_default=Now())
    fecha_fin = models.DateTimeField(null=True, blank=True)

    class Meta:
        db_table = 'tandas_practica'
        indexes = [models.Index(fields=['alumno_id', 'id'], name='idx_tandas_alumno')]
        constraints = [
            models.CheckConstraint(
                condition=models.Q(alumno_activo__isnull=True) | models.Q(alumno_activo=models.F('alumno_id')),
                name='ck_tanda_alumno_activo',
            ),
        ]


class TandaPregunta(models.Model):
    pk = models.CompositePrimaryKey('tanda_id', 'posicion')
    tanda = models.ForeignKey(TandaPractica, on_delete=models.DO_NOTHING)
    posicion = models.SmallIntegerField()
    pregunta = models.ForeignKey(Pregunta, on_delete=models.DO_NOTHING)
    respuesta = models.OneToOneField(RespuestaPractica, on_delete=models.DO_NOTHING, null=True, blank=True)

    class Meta:
        db_table = 'tanda_preguntas'
        constraints = [
            models.CheckConstraint(condition=models.Q(posicion__range=(1, 10)), name='ck_tanda_pregunta_posicion'),
            models.UniqueConstraint(fields=['tanda', 'pregunta'], name='uq_tanda_pregunta'),
        ]


class ContactoCampus(models.Model):
    perfil_id = models.BigIntegerField(primary_key=True)
    telefono = models.CharField(max_length=30, blank=True)
    intereses = models.CharField(max_length=250, blank=True)

    class Meta:
        db_table = 'contacto_campus'


class ClaseWeb(models.Model):
    docente_id = models.BigIntegerField()
    seccion_id = models.BigIntegerField()
    titulo = models.CharField(max_length=150)
    fin = models.DateTimeField()
    cerrada = models.BooleanField(db_default=False)

    class Meta:
        db_table = 'clases_web'
        indexes = [models.Index(fields=['cerrada', 'fin'], name='idx_clases_web_cierre')]


class AsistenciaWeb(models.Model):
    clase = models.ForeignKey(ClaseWeb, on_delete=models.DO_NOTHING)
    alumno_id = models.BigIntegerField()
    presente = models.BooleanField(db_default=True)

    class Meta:
        db_table = 'asistencias_web'
        constraints = [
            models.UniqueConstraint(fields=['clase', 'alumno_id'], name='uq_asistencia_clase_alumno'),
        ]


class NotificacionAcademica(models.Model):
    clase = models.ForeignKey(ClaseWeb, on_delete=models.DO_NOTHING)
    alumno_id = models.BigIntegerField()
    apoderado_id = models.BigIntegerField()
    descripcion = models.CharField(max_length=500)
    fecha = models.DateTimeField(db_default=Now())

    class Meta:
        db_table = 'notificaciones_academicas'
        constraints = [
            models.UniqueConstraint(fields=['clase', 'alumno_id', 'apoderado_id'], name='uq_aviso_clase_alumno_apod'),
        ]
