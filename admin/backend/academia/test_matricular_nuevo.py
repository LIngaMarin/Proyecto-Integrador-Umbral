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
            'password': 'ClaveAlumno321',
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

    def test_la_contrasena_es_obligatoria(self):
        datos = self.datos()
        del datos['password']
        respuesta = self.client.post('/api/matricular-nuevo/', datos, format='json')
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)
        self.assertIn('password', respuesta.data)
        self.assertFalse(User.objects.filter(email=datos['email']).exists())

    def datos_con_apoderado_nuevo(self, email='nuevo@test.pe'):
        datos = self.datos(email)
        del datos['apoderado']
        datos['nuevo_apoderado'] = {
            'first_name': 'Elena',
            'last_name': 'Valle',
            'email': 'elena@test.pe',
            'password': 'ClaveApoderado456',
            'telefono': '987654321',
        }
        return datos

    def test_registra_apoderado_y_alumno_con_accesos_propios(self):
        datos = self.datos_con_apoderado_nuevo()
        alta = self.client.post('/api/matricular-nuevo/', datos, format='json')
        self.assertEqual(alta.status_code, status.HTTP_201_CREATED)
        responsable = datos['nuevo_apoderado']
        apoderado = Apoderado.objects.get(perfil__user__email=responsable['email'])
        self.assertEqual(apoderado.telefono, responsable['telefono'])
        self.assertEqual(list(apoderado.hijos.values_list('user__email', flat=True)), [datos['email']])
        self.assertFalse(self.apoderado.hijos.exists())
        self.client.credentials()
        self.assertEqual(self.autenticar(datos['email'], datos['password']).data['rol'], Perfil.Rol.ALUMNO)
        self.assertEqual(self.autenticar(responsable['email'], responsable['password']).data['rol'], Perfil.Rol.APODERADO)

    def test_matricula_sin_cupo_no_crea_cuenta_del_apoderado(self):
        self.client.post('/api/matricular-nuevo/', self.datos('primero@test.pe'), format='json')
        datos = self.datos_con_apoderado_nuevo()
        respuesta = self.client.post('/api/matricular-nuevo/', datos, format='json')
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)
        self.assertFalse(User.objects.filter(email__in=[datos['email'], datos['nuevo_apoderado']['email']]).exists())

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
