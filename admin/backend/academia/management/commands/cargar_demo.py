"""Carga una academia de demostración con datos coherentes.

Uso:  python manage.py cargar_demo

Es idempotente: se puede ejecutar varias veces sin duplicar datos y no
modifica contraseñas de cuentas que ya existan. Todas las cuentas de
demostración usan el dominio @demo.umbral.pe.
"""
from datetime import date, datetime, time, timedelta
from decimal import Decimal
from os import getenv
from zoneinfo import ZoneInfo

from django.contrib.auth import get_user_model
from django.core.management.base import BaseCommand, CommandError
from django.db import transaction
from django.utils import timezone

from academia.horarios import HorarioSerializer
from academia.models import (
    Academia, Apoderado, Asistencia, Aula, Ciclo, ConfiguracionIA, Curso, ErrorTema, Festivo,
    Horario, Marca, Matricula, Perfil, Resultado, Seccion, Sede, Simulacro, Tema,
    UsoIA,
)

User = get_user_model()

DOMINIO = 'demo.umbral.pe'
ACADEMIA_DEMO = 'Academia Preuniversitaria Umbral'
CICLO_DEMO = 'Ciclo 2026-II'

SEDES = [
    ('Sede Lima Centro', 'Av. Abancay 1250, Cercado de Lima', 'Tel. 01 555 0101',
     ['A-101', 'A-102', 'A-103'], 35),
    ('Sede San Miguel', 'Av. La Marina 2480, San Miguel', 'Tel. 01 555 0202',
     ['B-201', 'B-202'], 30),
]

# (curso, docente, [(sección, aula, días, hora inicio, hora fin), ...])
CURSOS = [
    ('Matemática', ('Carlos', 'Ramírez'),
     [('A', 'A-101', (0, 2), time(8, 0), time(10, 0)),
      ('B', 'B-201', (0, 2), time(15, 0), time(17, 0))]),
    ('Física', ('Lucía', 'Fernández'),
     [('A', 'A-101', (0, 2), time(10, 15), time(12, 15)),
      ('B', 'B-201', (0, 2), time(17, 15), time(19, 15))]),
    ('Química', ('Jorge', 'Salazar'),
     [('A', 'A-102', (1, 3), time(8, 0), time(10, 0)),
      ('B', 'B-202', (1, 3), time(15, 0), time(17, 0))]),
    ('Comunicación', ('Patricia', 'Huamán'),
     [('A', 'A-102', (1, 3), time(10, 15), time(12, 15)),
      ('B', 'B-202', (1, 3), time(17, 15), time(19, 15))]),
]

# Refuerzos de la sección A. La sección B conserva sus propios horarios.
HORARIOS_TARDE = (
    ('Física', Horario.Dia.MARTES, time(16, 20), time(17, 40)),
    ('Química', Horario.Dia.MIERCOLES, time(18), time(19, 20)),
    ('Matemática', Horario.Dia.VIERNES, time(16, 20), time(17, 40)),
)

ALUMNOS = [
    ('Diego', 'Quispe Mamani'), ('Valeria', 'Torres Rojas'),
    ('Mateo', 'Castillo Vega'), ('Camila', 'Paredes León'),
    ('Sebastián', 'Mendoza Cruz'), ('Fernanda', 'Ríos Alarcón'),
    ('Joaquín', 'Silva Pinedo'), ('Andrea', 'Chávez Núñez'),
    ('Renzo', 'Gutiérrez Soto'), ('Daniela', 'Vargas Ibáñez'),
    ('Adrián', 'Campos Ledesma'), ('Luciana', 'Ortiz Benites'),
]

APODERADOS = [
    ('Rosa', 'Mamani Flores', '987000111', [0, 1]),
    ('Miguel', 'Castillo Reyes', '987000222', [2]),
    ('Elena', 'Silva Prado', '987000333', [6, 7]),
]

FESTIVOS = [
    (date(2026, 11, 1), 'Día de Todos los Santos'),
    (date(2026, 12, 8), 'Inmaculada Concepción'),
    (date(2026, 12, 25), 'Navidad'),
]

SIMULACROS = [('Simulacro 1', date(2026, 9, 26)), ('Simulacro 2', date(2026, 10, 17))]

# Temas de cada curso, del más al menos problemático (el primero concentra más errores).
TEMAS = {
    'Matemática': ['Álgebra', 'Geometría', 'Aritmética', 'Trigonometría'],
    'Física': ['Cinemática', 'Dinámica', 'Energía y trabajo'],
    'Química': ['Estequiometría', 'Enlace químico', 'Soluciones'],
    'Comunicación': ['Comprensión lectora', 'Razonamiento verbal', 'Ortografía'],
}
PESO_ERRORES = [4, 3, 2, 1]

# Asistencia de los últimos días hábiles (sin sábados, domingos ni festivos).
DIAS_DE_ASISTENCIA = 30
ENTRADA_TURNO_A = time(8, 0)
ENTRADA_TURNO_B = time(15, 0)

# Secciones con rendimiento bajo, para que el reporte muestre "refuerzo".
RENDIMIENTO_BAJO = {('Matemática', 'B'): 9.5, ('Química', 'B'): 10.0}


def correo(nombre, apellido):
    limpio = lambda s: (
        s.lower().split()[0]
        .replace('á', 'a').replace('é', 'e').replace('í', 'i')
        .replace('ó', 'o').replace('ú', 'u').replace('ñ', 'n')
    )
    return f'{limpio(nombre)}.{limpio(apellido)}@{DOMINIO}'


class Command(BaseCommand):
    help = 'Carga una academia de demostración (idempotente).'

    def add_arguments(self, parser):
        parser.add_argument(
            '--solo-horarios-tarde', action='store_true',
            help='Agrega los refuerzos de la sección A a la academia demo existente.',
        )

    @transaction.atomic
    def handle(self, *args, **opciones):
        if opciones['solo_horarios_tarde']:
            try:
                ciclo = Ciclo.objects.get(academia__nombre=ACADEMIA_DEMO, nombre=CICLO_DEMO)
            except (Ciclo.DoesNotExist, Ciclo.MultipleObjectsReturned) as error:
                raise CommandError('Se necesita un único ciclo de la academia de demostración.') from error
            creados = self._horarios_tarde(ciclo)
            self.stdout.write(self.style.SUCCESS(f'Clases de tarde agregadas: {creados}.'))
            return

        self.cuentas = []
        self.clave = getenv('UMBRAL_DEMO_PASSWORD')
        academia = (
            Academia.objects.filter(activa=True).order_by('id').first()
            or Academia.objects.create(nombre=ACADEMIA_DEMO)
        )

        sedes = {}
        aulas = {}
        for nombre, direccion, contacto, nombres_aulas, capacidad in SEDES:
            sede, _ = Sede.objects.get_or_create(
                academia=academia, nombre=nombre, direccion=direccion,
                defaults={'contacto': contacto},
            )
            sedes[nombre] = sede
            for aula in nombres_aulas:
                obj, _ = Aula.objects.get_or_create(
                    sede=sede, nombre=aula, defaults={'capacidad': capacidad}
                )
                aulas[aula] = obj
        sede_centro, sede_sm = sedes['Sede Lima Centro'], sedes['Sede San Miguel']

        self._usuario('Administrador', 'Demo', Perfil.Rol.ADMIN, None)
        self._usuario('Coordinador', 'Demo', Perfil.Rol.COORDINADOR, sede_centro)

        ciclo, _ = Ciclo.objects.get_or_create(
            academia=academia, nombre=CICLO_DEMO,
            defaults={'fecha_inicio': date(2026, 8, 17), 'fecha_fin': date(2026, 12, 18)},
        )

        for fecha, nombre in FESTIVOS:
            Festivo.objects.get_or_create(
                academia=academia, fecha=fecha, defaults={'nombre': nombre}
            )

        alumnos = [
            self._usuario(n, a, Perfil.Rol.ALUMNO, sede_centro if i < 6 else sede_sm)
            for i, (n, a) in enumerate(ALUMNOS)
        ]

        docentes = []
        secciones = {}
        for nombre_curso, (dn, da), turnos in CURSOS:
            docente = self._usuario(dn, da, Perfil.Rol.DOCENTE, sede_centro)
            docentes.append(docente)
            curso, _ = Curso.objects.get_or_create(ciclo=ciclo, nombre=nombre_curso)
            for letra, nombre_aula, dias, inicio, fin in turnos:
                seccion, _ = Seccion.objects.get_or_create(
                    curso=curso, nombre=letra,
                    defaults={'aula': aulas[nombre_aula], 'cupo': 30},
                )
                secciones[(nombre_curso, letra)] = seccion
                for dia in dias:
                    Horario.objects.get_or_create(
                        seccion=seccion, docente=docente, aula=aulas[nombre_aula],
                        dia_semana=dia, hora_inicio=inicio,
                        defaults={'hora_fin': fin},
                    )

        if academia.nombre == ACADEMIA_DEMO:
            self._horarios_tarde(ciclo)

        # Los 6 primeros alumnos van a la sección A de todos los cursos y el resto a la B.
        matriculas = {}
        for i, alumno in enumerate(alumnos):
            letra = 'A' if i < 6 else 'B'
            for nombre_curso, _, _ in CURSOS:
                m, _ = Matricula.objects.get_or_create(
                    alumno=alumno, seccion=secciones[(nombre_curso, letra)]
                )
                matriculas[(i, nombre_curso)] = m

        # Los simulacros semanales se asocian al curso y cubren ambas secciones.
        hoy = timezone.localdate()
        sabado = hoy + timedelta(days=(5 - hoy.weekday()) % 7)
        fechas_semanales = [sabado + timedelta(weeks=semana) for semana in range(9)]

        for indice_curso, (nombre_curso, _, _) in enumerate(CURSOS):
            curso = Curso.objects.get(ciclo=ciclo, nombre=nombre_curso)
            for fecha in fechas_semanales:
                Simulacro.objects.get_or_create(
                    curso=curso, nombre=f'Simulacro semanal · {curso.nombre} · {fecha:%d/%m/%Y}',
                    defaults={'fecha': fecha, 'activa': True},
                )
            for indice_sim, (nombre_sim, fecha) in enumerate(SIMULACROS):
                simulacro, _ = Simulacro.objects.get_or_create(
                    curso=curso, nombre=nombre_sim, defaults={'fecha': fecha}
                )
                for i in range(len(alumnos)):
                    letra = 'A' if i < 6 else 'B'
                    base = RENDIMIENTO_BAJO.get((nombre_curso, letra), 14.5)
                    variacion = ((i * 7 + indice_curso * 3 + indice_sim * 2) % 5) - 2
                    puntaje = min(20.0, max(0.0, base + variacion))
                    resultado, _ = Resultado.objects.get_or_create(
                        simulacro=simulacro, matricula=matriculas[(i, nombre_curso)],
                        defaults={'puntaje': Decimal(str(puntaje))},
                    )
                    self._errores_por_tema(curso, resultado, puntaje)

        self._asistencias(alumnos)

        for nombre, apellido, telefono, hijos in APODERADOS:
            perfil = self._usuario(nombre, apellido, Perfil.Rol.APODERADO, None)
            apoderado, _ = Apoderado.objects.get_or_create(
                perfil=perfil, defaults={'telefono': telefono}
            )
            apoderado.hijos.add(*[alumnos[i] for i in hijos])

        Marca.objects.get_or_create(
            academia=academia,
            defaults={'color_primario': '#0F766E', 'color_secundario': '#0F4C4A'},
        )
        ConfiguracionIA.objects.get_or_create(academia=academia)
        for docente, usos in zip(docentes, (12, 5, 0, 2)):
            if usos and not UsoIA.objects.filter(docente=docente).exists():
                UsoIA.objects.bulk_create([UsoIA(docente=docente) for _ in range(usos)])

        self._resumen(academia)

    def _horarios_tarde(self, ciclo):
        creados = 0
        for curso, dia, inicio, fin in HORARIOS_TARDE:
            bloques = Horario.objects.filter(
                seccion__curso__ciclo=ciclo, seccion__curso__nombre=curso,
                seccion__nombre='A', activa=True,
            )
            if bloques.filter(dia_semana=dia, hora_inicio=inicio, hora_fin=fin).exists():
                continue
            base = bloques.order_by('dia_semana', 'hora_inicio', 'id').first()
            if base is None:
                raise CommandError(f'Falta un horario base para {curso}, sección A.')
            formulario = HorarioSerializer(data={
                'seccion': base.seccion_id, 'docente': base.docente_id, 'aula': base.aula_id,
                'dia_semana': dia, 'hora_inicio': inicio, 'hora_fin': fin, 'activa': True,
            })
            if not formulario.is_valid():
                raise CommandError(f'{curso}, sección A: {formulario.errors}')
            formulario.save()
            creados += 1
        return creados

    def _errores_por_tema(self, curso, resultado, puntaje):
        """Reparte los puntos perdidos entre los temas, con más peso en los primeros."""
        for orden, nombre in enumerate(TEMAS[curso.nombre]):
            tema, _ = Tema.objects.get_or_create(curso=curso, nombre=nombre)
            cantidad = round((20 - puntaje) * PESO_ERRORES[orden] / 10)
            ErrorTema.objects.get_or_create(
                resultado=resultado, tema=tema, defaults={'cantidad': cantidad}
            )

    def _asistencias(self, alumnos):
        """Registra la asistencia de cada alumno en los últimos días hábiles.

        El patrón es fijo (no aleatorio): algunas faltas y tardanzas repartidas, para
        que el portal del apoderado tenga algo que mostrar.
        """
        hoy = datetime.now(ZoneInfo('America/Lima')).date()
        festivos = {fecha for fecha, _ in FESTIVOS}
        dia = hoy - timedelta(days=1)
        ultimo = hoy - timedelta(days=DIAS_DE_ASISTENCIA)
        habiles = 0
        while dia >= ultimo:
            if dia.weekday() < 5 and dia not in festivos:
                for i, alumno in enumerate(alumnos):
                    self._asistencia(i, alumno, dia, habiles)
                habiles += 1
            dia -= timedelta(days=1)

    def _asistencia(self, indice, alumno, dia, orden):
        entrada = ENTRADA_TURNO_A if indice < 6 else ENTRADA_TURNO_B
        sorteo = (indice * 5 + orden * 3) % 17
        base = datetime.combine(dia, entrada)
        if sorteo == 0:
            estado, hora = Asistencia.Estado.FALTA, None
        elif sorteo <= 2:
            estado = Asistencia.Estado.TARDANZA
            hora = (base + timedelta(minutes=10 + (indice + orden) % 20)).time()
        else:
            estado = Asistencia.Estado.PRESENTE
            hora = (base - timedelta(minutes=5 + (indice + orden) % 10)).time()
        Asistencia.objects.get_or_create(
            alumno=alumno, fecha=dia, defaults={'estado': estado, 'hora_registro': hora}
        )

    def _usuario(self, nombre, apellido, rol, sede):
        email = correo(nombre, apellido)
        user, creado = User.objects.get_or_create(
            username=email,
            defaults={'email': email, 'first_name': nombre, 'last_name': apellido},
        )
        if creado:
            if not self.clave:
                raise CommandError('Define UMBRAL_DEMO_PASSWORD para crear las cuentas de demostración.')
            user.set_password(self.clave)
            user.save()
        perfil, _ = Perfil.objects.get_or_create(
            user=user, defaults={'rol': rol, 'sede': sede}
        )
        self.cuentas.append((perfil.get_rol_display(), f'{nombre} {apellido}', email))
        return perfil

    def _resumen(self, academia):
        self.stdout.write(self.style.SUCCESS(f'Datos de demostración listos en "{academia.nombre}".'))
        for rol, nombre, email in self.cuentas:
            self.stdout.write(f'  {rol:<22} {nombre:<24} {email}')
