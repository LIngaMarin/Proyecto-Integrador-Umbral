from datetime import timedelta

from django.apps import apps
from django.db.models import Count, Exists, OuterRef, Q, Subquery
from django.shortcuts import get_object_or_404
from django.utils import timezone
from rest_framework.response import Response
from rest_framework.views import APIView

from .apoderados import EsApoderado
from .asistencia_hijo import hoy
from .models import Horario, Matricula, Seccion


class CampusHijoView(APIView):
    permission_classes = [EsApoderado]

    def get(self, request, pk):
        perfil = request.user.perfil
        hijo = get_object_or_404(perfil.apoderado.hijos, pk=pk, user__is_active=True, rol='ALUMNO')
        matriculas = Matricula.objects.filter(alumno=hijo, activa=True)
        secciones = matriculas.filter(seccion__activa=True, seccion__curso__activo=True).values('seccion_id')
        cursos = {
            fila['seccion__curso_id']: {'id': fila['seccion__curso_id'], 'nombre': fila['seccion__curso__nombre'], 'clases': []}
            for fila in matriculas.filter(seccion_id__in=secciones).values(
                'seccion__curso_id', 'seccion__curso__nombre',
            ).order_by('seccion__curso__nombre', 'seccion__curso_id').distinct()
        }
        bloques = Horario.objects.filter(activa=True, seccion_id__in=secciones).select_related(
            'seccion__curso', 'docente__user', 'aula',
        )
        horario = [
            {'id': h.id, 'curso': h.seccion.curso.nombre, 'seccion': h.seccion.nombre,
             'aula': h.aula.nombre, 'dia': h.get_dia_semana_display(),
             'inicio': h.hora_inicio.strftime('%H:%M'), 'fin': h.hora_fin.strftime('%H:%M'),
             'docente': h.docente.user.get_full_name() or h.docente.user.email}
            for h in bloques
        ]
        rondas, avisos = [], []
        if apps.is_installed('campus_data'):
            from campus_data.models import AsistenciaWeb, ClaseWeb, NotificacionAcademica, TandaPregunta

            marcas = AsistenciaWeb.objects.filter(clase_id=OuterRef('pk'), alumno_id=hijo.id)
            matricula_en_fecha = matriculas.filter(seccion_id=OuterRef('seccion_id'), creado_en__lte=OuterRef('fin'))
            ausencias = NotificacionAcademica.objects.filter(clase_id=OuterRef('pk'), alumno_id=hijo.id)
            clases = ClaseWeb.objects.filter(
                cerrada=True, fin__date__gte=hoy() - timedelta(days=29),
            ).annotate(presente=Subquery(marcas.values('presente')[:1])).filter(
                Exists(marcas) | Exists(matricula_en_fecha) | Exists(ausencias),
            ).order_by('-fin', '-id')
            cursos_seccion = Seccion.objects.filter(id__in=clases.values('seccion_id')).select_related('curso').in_bulk()
            for clase in clases:
                seccion = cursos_seccion.get(clase.seccion_id)
                if seccion:
                    curso = cursos.setdefault(seccion.curso_id, {
                        'id': seccion.curso_id, 'nombre': seccion.curso.nombre, 'clases': [],
                    })
                    curso['clases'].append({'id': clase.id, 'fecha': timezone.localtime(clase.fin).date(), 'presente': bool(clase.presente)})
            rondas = list(TandaPregunta.objects.filter(
                tanda__alumno_id=hijo.id, tanda__fecha_fin__isnull=False,
            ).values('tanda_id', 'tanda__curso_nombre', 'tanda__dificultad', 'tanda__fecha_fin').annotate(
                total=Count('respuesta'), correctas=Count('respuesta', filter=Q(respuesta__correcta=True)),
            ).filter(total=10).order_by('-tanda__fecha_fin', '-tanda_id')[:30])
            avisos = list(NotificacionAcademica.objects.filter(
                apoderado_id=perfil.id, alumno_id=hijo.id,
            ).order_by('-fecha', '-id').values('id', 'fecha', 'descripcion')[:30])
        return Response({'cursos': list(cursos.values()), 'horario': horario, 'rondas': rondas, 'avisos': avisos})
