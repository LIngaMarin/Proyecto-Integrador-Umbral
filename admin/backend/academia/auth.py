from rest_framework.permissions import BasePermission
from rest_framework import serializers
from rest_framework.exceptions import PermissionDenied
from rest_framework_simplejwt.serializers import TokenObtainPairSerializer
from rest_framework_simplejwt.views import TokenObtainPairView


class EsAdministrador(BasePermission):
    def has_permission(self, request, view):
        usuario = request.user
        if not usuario or not usuario.is_authenticated:
            return False
        perfil = getattr(usuario, 'perfil', None)
        return bool(perfil and perfil.rol == 'ADMIN')


class LoginSerializer(TokenObtainPairSerializer):
    def validate(self, attrs):
        datos = super().validate(attrs)
        perfil = getattr(self.user, 'perfil', None)
        datos['rol'] = perfil.rol if perfil else None
        datos['nombre'] = self.user.get_full_name() or self.user.username
        datos['debe_cambiar_clave'] = bool(perfil and perfil.debe_cambiar_clave)
        return datos


class LoginView(TokenObtainPairView):
    serializer_class = LoginSerializer


class LoginPortalSerializer(LoginSerializer):
    perfil = serializers.ChoiceField(choices=('gestion', 'apoderado'), write_only=True, required=True)

    def validate(self, attrs):
        acceso = attrs.pop('perfil')
        datos = super().validate(attrs)
        roles = ('ADMIN', 'COORDINADOR') if acceso == 'gestion' else ('APODERADO',)
        if datos['rol'] not in roles:
            raise PermissionDenied('La cuenta no corresponde al acceso seleccionado.')
        return datos


class LoginPortalView(TokenObtainPairView):
    serializer_class = LoginPortalSerializer


class EsAdminOCoordinador(BasePermission):
    def has_permission(self, request, view):
        usuario = request.user
        if not usuario or not usuario.is_authenticated:
            return False
        perfil = getattr(usuario, 'perfil', None)
        return bool(perfil and perfil.rol in ('ADMIN', 'COORDINADOR'))
