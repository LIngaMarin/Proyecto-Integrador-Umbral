from datetime import date

from django.contrib.auth.models import User
from django.core import mail
from rest_framework import status
from rest_framework.test import APITestCase

from .models import Academia, Apoderado, Ciclo, Curso, Matricula, Perfil, Seccion


class MatricularNuevoAlumnoTests(APITestCase):
    def setUp(self):
        user = User.objects.create_user(
            username='coord@test.pe', email='coord@test.pe', password='clave12345'
        )
        Perfil.objects.create(user=user, rol=Perfil.Rol.COORDINADOR)
        academia = Academia.objects.create(nombre='Academia Test')
        ciclo = Ciclo.objects.create(
            academia=academia, nombre='2026-II',
            fecha_inicio=date(2026, 8, 1), fecha_fin=date(2026, 12, 20),
        )
        curso = Curso.objects.create(ciclo=ciclo, nombre='Matemática')
        self.seccion = Seccion.objects.create(curso=curso, nombre='A', cupo=1)
        tutor = User.objects.create_user(username='tutor@test.pe', email='tutor@test.pe', password='prueba123')
        self.apoderado = Apoderado.objects.create(perfil=Perfil.objects.create(user=tutor, rol=Perfil.Rol.APODERADO))
        self.autenticar('coord@test.pe', 'clave12345')

    def autenticar(self, email, clave):
        respuesta = self.client.post(
            '/api/auth/login/', {'username': email, 'password': clave}, format='json'
        )
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {respuesta.data['access']}")
        return respuesta

    def datos(self, email='nuevo@test.pe'):
        return {
            'first_name': 'Rosa',
            'last_name': 'Quispe',
            'email': email,
            'seccion': self.seccion.id,
            'apoderado': self.apoderado.id,
        }

    def test_crea_alumno_matricula_y_vincula_apoderado(self):
        respuesta = self.client.post('/api/matricular-nuevo/', self.datos(), format='json')
        self.assertEqual(respuesta.status_code, status.HTTP_201_CREATED)
        self.assertFalse(respuesta.data['correo_enviado'])
        self.assertEqual(Matricula.objects.count(), 1)
        self.assertEqual(Perfil.objects.get(user__email='nuevo@test.pe').rol, Perfil.Rol.ALUMNO)
        self.assertTrue(self.apoderado.hijos.filter(user__email='nuevo@test.pe').exists())
        self.assertEqual(len(mail.outbox), 0)

    def test_la_contrasena_generada_permite_iniciar_sesion(self):
        alta = self.client.post('/api/matricular-nuevo/', self.datos(), format='json')
        clave = alta.data['clave_generada']
        self.client.credentials()
        respuesta = self.client.post(
            '/api/auth/login/',
            {'username': 'nuevo@test.pe', 'password': clave},
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_200_OK)

    def test_correo_repetido_se_rechaza(self):
        self.client.post('/api/matricular-nuevo/', self.datos(), format='json')
        respuesta = self.client.post(
            '/api/matricular-nuevo/',
            {**self.datos(), 'seccion': self.seccion.id},
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)
        self.assertIn('email', respuesta.data)

    def test_seccion_llena_no_deja_usuario_a_medias(self):
        self.client.post('/api/matricular-nuevo/', self.datos('uno@test.pe'), format='json')
        respuesta = self.client.post(
            '/api/matricular-nuevo/', self.datos('dos@test.pe'), format='json'
        )
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)
        self.assertFalse(User.objects.filter(email='dos@test.pe').exists())

    def test_clave_asignada_no_se_devuelve(self):
        datos = {**self.datos(), 'password': 'ClaveManual987'}
        respuesta = self.client.post('/api/matricular-nuevo/', datos, format='json')
        self.assertEqual(respuesta.status_code, status.HTTP_201_CREATED)
        self.assertIsNone(respuesta.data['clave_generada'])
        self.assertTrue(User.objects.get(email=datos['email']).check_password(datos['password']))
