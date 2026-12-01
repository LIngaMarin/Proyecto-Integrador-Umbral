from rest_framework import permissions, status, viewsets
from rest_framework.response import Response

from .auth import EsAdminOCoordinador, EsAdministrador
from .models import Aula, Ciclo, Curso, Sede
from .serializers import (
    AulaSerializer,
    CicloSerializer,
    CursoSerializer,
    SedeSerializer,
)


class PermisosInfraestructuraMixin:
    """HU 1 y 2: leer sedes, aulas, ciclos y cursos lo hacen el administrador y el coordinador
    (los necesitan para armar horarios y matrículas); crear, editar y desactivar es solo del
    administrador. Es el mismo criterio de AcademiaViewSet y FestivoViewSet."""

    def get_permissions(self):
        if self.request.method in permissions.SAFE_METHODS:
            return [EsAdminOCoordinador()]
        return [EsAdministrador()]


class DesactivarMixin:
    campo_estado = 'activa'

    def destroy(self, request, *args, **kwargs):
        objeto = self.get_object()
        setattr(objeto, self.campo_estado, False)
        objeto.save()
        return Response(status=status.HTTP_204_NO_CONTENT)


class FiltroPorPadreMixin:
    parametro_filtro = None
    campo_filtro = None

    def get_queryset(self):
        queryset = super().get_queryset()
        valor = self.request.query_params.get(self.parametro_filtro)
        if valor:
            queryset = queryset.filter(**{self.campo_filtro: valor})
        return queryset


class SedeViewSet(PermisosInfraestructuraMixin, DesactivarMixin, FiltroPorPadreMixin, viewsets.ModelViewSet):
    queryset = Sede.objects.all().order_by('id')
    serializer_class = SedeSerializer
    parametro_filtro = 'academia'
    campo_filtro = 'academia_id'


class AulaViewSet(PermisosInfraestructuraMixin, DesactivarMixin, FiltroPorPadreMixin, viewsets.ModelViewSet):
    queryset = Aula.objects.all().order_by('id')
    serializer_class = AulaSerializer
    parametro_filtro = 'sede'
    campo_filtro = 'sede_id'


class CicloViewSet(PermisosInfraestructuraMixin, DesactivarMixin, FiltroPorPadreMixin, viewsets.ModelViewSet):
    queryset = Ciclo.objects.all().order_by('id')
    serializer_class = CicloSerializer
    campo_estado = 'activo'
    parametro_filtro = 'academia'
    campo_filtro = 'academia_id'


class CursoViewSet(PermisosInfraestructuraMixin, DesactivarMixin, FiltroPorPadreMixin, viewsets.ModelViewSet):
    queryset = Curso.objects.all().order_by('id')
    serializer_class = CursoSerializer
    campo_estado = 'activo'
    parametro_filtro = 'ciclo'
    campo_filtro = 'ciclo_id'
