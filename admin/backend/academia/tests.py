from django.contrib.auth.models import User
from rest_framework import status
from rest_framework.test import APITestCase

from .models import Academia, Perfil, Sede


def crear_usuario(email, rol):
    user = User.objects.create_user(username=email, email=email, password='clave12345')
    Perfil.objects.create(user=user, rol=rol)
    return user


def autenticar(client, email):
    respuesta = client.post(
        '/api/auth/login/', {'username': email, 'password': 'clave12345'}, format='json'
    )
    client.credentials(HTTP_AUTHORIZATION=f"Bearer {respuesta.data['access']}")


class AcademiaApiTests(APITestCase):
    def setUp(self):
        crear_usuario('admin@test.pe', Perfil.Rol.ADMIN)
        autenticar(self.client, 'admin@test.pe')
        self.academia = Academia.objects.create(nombre='Academia Test')
        self.sede = Sede.objects.create(
            academia=self.academia, nombre='Sede Centro', direccion='Av. 1'
        )

    def test_crear_sede(self):
        respuesta = self.client.post(
            '/api/sedes/',
            {'academia': self.academia.id, 'nombre': 'Sede Norte', 'direccion': 'Av. 2'},
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_201_CREATED)

    def test_sede_duplicada_se_rechaza(self):
        respuesta = self.client.post(
            '/api/sedes/',
            {'academia': self.academia.id, 'nombre': 'Sede Centro', 'direccion': 'Av. 1'},
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)

    def test_eliminar_sede_la_desactiva(self):
        respuesta = self.client.delete(f'/api/sedes/{self.sede.id}/')
        self.assertEqual(respuesta.status_code, status.HTTP_204_NO_CONTENT)
        self.sede.refresh_from_db()
        self.assertFalse(self.sede.activa)

    def test_crear_aula(self):
        respuesta = self.client.post(
            '/api/aulas/',
            {'sede': self.sede.id, 'nombre': 'Aula 101', 'capacidad': 30},
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_201_CREATED)

    def test_aula_con_capacidad_cero_se_rechaza(self):
        respuesta = self.client.post(
            '/api/aulas/',
            {'sede': self.sede.id, 'nombre': 'Aula 102', 'capacidad': 0},
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)

    def test_ciclo_con_fechas_invalidas_se_rechaza(self):
        respuesta = self.client.post(
            '/api/ciclos/',
            {
                'academia': self.academia.id,
                'nombre': 'Ciclo malo',
                'fecha_inicio': '2026-10-01',
                'fecha_fin': '2026-09-01',
            },
            format='json',
        )
        self.assertEqual(respuesta.status_code, status.HTTP_400_BAD_REQUEST)

    def test_crear_ciclo_y_curso(self):
        ciclo = self.client.post(
            '/api/ciclos/',
            {
                'academia': self.academia.id,
                'nombre': 'Ciclo 2026-II',
                'fecha_inicio': '2026-10-01',
                'fecha_fin': '2027-02-01',
            },
            format='json',
        )
        self.assertEqual(ciclo.status_code, status.HTTP_201_CREATED)
        curso = self.client.post(
            '/api/cursos/',
            {'ciclo': ciclo.data['id'], 'nombre': 'Matemática'},
            format='json',
        )
        self.assertEqual(curso.status_code, status.HTTP_201_CREATED)


class PermisosInfraestructuraTests(APITestCase):
    """HU 1 y 2: sedes, aulas, ciclos y cursos no se pueden usar sin sesión ni con un rol que no corresponde."""

    RUTAS = ['sedes', 'aulas', 'ciclos', 'cursos']

    def setUp(self):
        crear_usuario('admin@test.pe', Perfil.Rol.ADMIN)
        crear_usuario('coord@test.pe', Perfil.Rol.COORDINADOR)
        crear_usuario('docente@test.pe', Perfil.Rol.DOCENTE)
        academia = Academia.objects.create(nombre='Academia Test')
        self.sede = Sede.objects.create(academia=academia, nombre='Central', direccion='Av. 1')

    def test_sin_token_todo_se_rechaza_con_401(self):
        for ruta in self.RUTAS:
            self.assertEqual(self.client.get(f'/api/{ruta}/').status_code, 401, ruta)
            self.assertEqual(self.client.post(f'/api/{ruta}/', {}, format='json').status_code, 401, ruta)
        self.assertEqual(self.client.delete(f'/api/sedes/{self.sede.id}/').status_code, 401)
        self.sede.refresh_from_db()
        self.assertTrue(self.sede.activa)

    def test_docente_no_puede_ni_leer(self):
        autenticar(self.client, 'docente@test.pe')
        for ruta in self.RUTAS:
            self.assertEqual(self.client.get(f'/api/{ruta}/').status_code, 403, ruta)

    def test_coordinador_lee_pero_no_modifica(self):
        autenticar(self.client, 'coord@test.pe')
        for ruta in self.RUTAS:
            self.assertEqual(self.client.get(f'/api/{ruta}/').status_code, 200, ruta)
        crear = self.client.post('/api/sedes/', {'academia': self.sede.academia_id, 'nombre': 'Norte', 'direccion': 'Av. 9'}, format='json')
        self.assertEqual(crear.status_code, 403)
        self.assertEqual(self.client.delete(f'/api/sedes/{self.sede.id}/').status_code, 403)
        self.sede.refresh_from_db()
        self.assertTrue(self.sede.activa)
