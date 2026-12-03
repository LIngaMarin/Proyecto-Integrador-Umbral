import secrets
import string

from django.conf import settings
from django.contrib.auth.models import User
from django.core.mail import send_mail
from django.db import transaction
from rest_framework import serializers, status, viewsets
from rest_framework.decorators import action
from rest_framework.permissions import IsAuthenticated
from rest_framework.response import Response
from rest_framework.views import APIView

from .auth import EsAdministrador
from .models import Perfil


class UsuarioSerializer(serializers.ModelSerializer):
    email = serializers.EmailField(source='user.email', max_length=150)
    first_name = serializers.CharField(source='user.first_name')
    last_name = serializers.CharField(source='user.last_name')
    activo = serializers.BooleanField(source='user.is_active', required=False)
    password = serializers.CharField(
        write_only=True, required=False, min_length=8, max_length=128, trim_whitespace=False,
    )

    class Meta:
        model = Perfil
        fields = ['id', 'email', 'first_name', 'last_name', 'password', 'rol', 'sede', 'activo']

    def validate_password(self, password):
        if not password.strip():
            raise serializers.ValidationError('Escribe una contraseña con al menos un carácter visible.')
        return password

    def validate(self, datos):
        # Alumnos y docentes pertenecen siempre a una sede (se exige al crear o al cambiarla).
        if self.instance is None or 'sede' in datos or 'rol' in datos:
            rol = datos.get('rol', getattr(self.instance, 'rol', None))
            sede = datos['sede'] if 'sede' in datos else getattr(self.instance, 'sede', None)
            if rol in (Perfil.Rol.ALUMNO, Perfil.Rol.DOCENTE) and sede is None:
                raise serializers.ValidationError({'sede': 'Selecciona la sede del alumno o docente.'})
        email = datos.get('user', {}).get('email')
        if email:
            existentes = User.objects.filter(username__iexact=email)
            if self.instance:
                existentes = existentes.exclude(pk=self.instance.user_id)
            if existentes.exists():
                raise serializers.ValidationError(
                    {'email': 'Ya existe un usuario con este correo.'}
                )
        return datos

    def create(self, validated_data):
        datos_user = validated_data.pop('user', {})
        password = validated_data.pop('password', None)
        if not password:
            raise serializers.ValidationError({'password': 'La contraseña es obligatoria.'})
        user = User.objects.create_user(
            username=datos_user['email'],
            email=datos_user['email'],
            password=password,
            first_name=datos_user.get('first_name', ''),
            last_name=datos_user.get('last_name', ''),
            is_active=datos_user.get('is_active', True),
        )
        return Perfil.objects.create(user=user, **validated_data)

    def update(self, instance, validated_data):
        datos_user = validated_data.pop('user', {})
        password = validated_data.pop('password', None)
        user = instance.user
        for campo, valor in datos_user.items():
            setattr(user, campo, valor)
        if 'email' in datos_user:
            user.username = datos_user['email']
        if password:
            user.set_password(password)
        user.save()
        for campo, valor in validated_data.items():
            setattr(instance, campo, valor)
        instance.save()
        return instance


class UsuarioViewSet(viewsets.ModelViewSet):
    queryset = Perfil.objects.select_related('user').order_by('id')
    serializer_class = UsuarioSerializer
    permission_classes = [EsAdministrador]

    def get_queryset(self):
        queryset = super().get_queryset()
        rol = self.request.query_params.get('rol')
        if rol:
            queryset = queryset.filter(rol=rol)
        return queryset

    def destroy(self, request, *args, **kwargs):
        perfil = self.get_object()
        perfil.user.is_active = False
        perfil.user.save()
        return Response(status=status.HTTP_204_NO_CONTENT)


def generar_clave_temporal(largo=10):
    alfabeto = string.ascii_letters + string.digits
    return ''.join(secrets.choice(alfabeto) for _ in range(largo))


class RestablecerClaveSerializer(serializers.Serializer):
    entrega = serializers.ChoiceField(choices=['manual', 'correo'], default='correo')
    password = serializers.CharField(required=False, min_length=8, max_length=128, trim_whitespace=False)

    def validate_password(self, password):
        if not password.strip():
            raise serializers.ValidationError('Escribe una contraseña con al menos un carácter visible.')
        return password

    def validate(self, data):
        if data['entrega'] == 'correo' and 'password' in data:
            raise serializers.ValidationError({'password': 'Usa entrega manual para asignar una contraseña.'})
        return data


def restablecer_clave(self, request, pk=None):
    perfil = self.get_object()
    entrada = RestablecerClaveSerializer(data=request.data)
    entrada.is_valid(raise_exception=True)
    datos = entrada.validated_data
    if datos['entrega'] == 'manual':
        nueva = datos.get('password') or generar_clave_temporal(16)
        with transaction.atomic():
            perfil.user.set_password(nueva)
            perfil.user.save(update_fields=['password'])
            perfil.debe_cambiar_clave = False
            perfil.save(update_fields=['debe_cambiar_clave'])
        return Response({'detalle': 'Contraseña actualizada para entrega manual.',
                         'clave_generada': nueva if 'password' not in datos else None,
                         'correo_enviado': False}, headers={'Cache-Control': 'no-store'})
    if settings.EMAIL_BACKEND in (
        'django.core.mail.backends.console.EmailBackend',
        'django.core.mail.backends.dummy.EmailBackend',
        'django.core.mail.backends.filebased.EmailBackend',
    ):
        return Response({'error': 'El servidor no tiene envío de correo habilitado. Usa la entrega manual.'},
                        status=status.HTTP_503_SERVICE_UNAVAILABLE)
    temporal = generar_clave_temporal()
    try:
        with transaction.atomic():
            perfil.user.set_password(temporal)
            perfil.user.save()
            perfil.debe_cambiar_clave = True
            perfil.save()
            enviados = send_mail(
                'Tu contraseña de Umbral fue restablecida',
                (
                    f'Hola {perfil.user.first_name or perfil.user.username},\n\n'
                    'Un administrador restableció tu contraseña.\n'
                    f'Usuario: {perfil.user.email}\n'
                    f'Contraseña temporal: {temporal}\n\n'
                    'Al ingresar se te pedirá crear una contraseña nueva.\n'
                ),
                settings.DEFAULT_FROM_EMAIL,
                [perfil.user.email],
                fail_silently=False,
            )
            if enviados != 1:
                raise RuntimeError("El servicio de correo no aceptó el mensaje")
    except Exception:
        return Response(
            {'error': 'No se pudo enviar el correo; la contraseña no fue cambiada.'},
            status=status.HTTP_502_BAD_GATEWAY,
        )
    return Response({'detalle': 'Contraseña restablecida y enviada por correo.'})


UsuarioViewSet.restablecer_clave = action(
    detail=True, methods=['post'], url_path='restablecer-clave'
)(restablecer_clave)


class CambiarClaveSerializer(serializers.Serializer):
    clave_actual = serializers.CharField()
    clave_nueva = serializers.CharField(min_length=8)


class CambiarClaveView(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request):
        serializer = CambiarClaveSerializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        usuario = request.user
        if not usuario.check_password(serializer.validated_data['clave_actual']):
            return Response(
                {'clave_actual': ['La contraseña actual es incorrecta.']},
                status=status.HTTP_400_BAD_REQUEST,
            )
        usuario.set_password(serializer.validated_data['clave_nueva'])
        usuario.save()
        perfil = getattr(usuario, 'perfil', None)
        if perfil:
            perfil.debe_cambiar_clave = False
            perfil.save()
        return Response({'detalle': 'Contraseña actualizada.'})
