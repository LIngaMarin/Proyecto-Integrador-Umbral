from datetime import datetime, time, timedelta

from django.apps import apps
from django.core.management.base import BaseCommand, CommandError
from django.db import transaction
from django.utils import timezone

from academia.models import Matricula, Seccion
from .cargar_demo import ALUMNOS, correo


# Total de clases y presencias de referencia. La posición de cada falta varía por alumno.
ASISTENCIA = {
    'Biología': (11, 9), 'Comunicación': (9, 8), 'Economía': (10, 8),
    'Física': (10, 7), 'Geografía': (8, 6), 'Historia': (12, 9), 'Inglés': (10, 9),
    'Matemática': (10, 7), 'Química': (10, 5), 'Razonamiento Matemático': (11, 8),
}


class Command(BaseCommand):
    help = 'Registra asistencia variada para las cuentas de la academia de demostración.'

    @transaction.atomic
    def handle(self, *args, **options):
        if not apps.is_installed('campus_data'):
            raise CommandError('Este comando usa el perfil MariaDB.')
        from campus_data.models import AsistenciaWeb, ClaseWeb

        alumnos_demo = [correo(nombre, apellido) for nombre, apellido in ALUMNOS]
        secciones = Seccion.objects.select_for_update().filter(
            curso__nombre__in=ASISTENCIA, curso__ciclo__academia__nombre='Academia Preuniversitaria Umbral',
            activa=True,
        ).select_related('curso')
        hoy = timezone.localdate()
        nuevas = 0
        for seccion in secciones:
            alumnos = list(Matricula.objects.filter(
                seccion=seccion, activa=True, alumno__user__username__in=alumnos_demo,
            ).order_by('alumno_id').values_list('alumno_id', flat=True))
            horario = seccion.horarios.filter(activa=True).first()
            if not alumnos or horario is None:
                continue
            total, presentes = ASISTENCIA[seccion.curso.nombre]
            if ClaseWeb.objects.filter(seccion_id=seccion.id, titulo='Verificación demo · Presencia en Matemática').exists() and ClaseWeb.objects.filter(
                seccion_id=seccion.id, titulo='Verificación demo · Inasistencia en Matemática',
            ).exists():
                total -= 2
                presentes -= 1
            for indice in range(total):
                fecha = hoy - timedelta(days=1 + indice * 2)
                fin = timezone.make_aware(datetime.combine(fecha, time(8 if seccion.nombre == 'A' else 15, 40)))
                clase, creada = ClaseWeb.objects.get_or_create(
                    seccion_id=seccion.id, titulo=f'Clase programada · {indice + 1}',
                    defaults={'docente_id': horario.docente_id, 'fin': fin, 'cerrada': True},
                )
                if not clase.cerrada:
                    continue
                nuevas += creada
                for orden, alumno in enumerate(alumnos):
                    presente = ((indice + orden) % total) * presentes % total + presentes >= total
                    AsistenciaWeb.objects.get_or_create(
                        clase=clase, alumno_id=alumno, defaults={'presente': presente},
                    )
        self.stdout.write(self.style.SUCCESS(f'Clases de ejemplo nuevas: {nuevas}.'))
