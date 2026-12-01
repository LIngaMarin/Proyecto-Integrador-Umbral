# Umbral

Plataforma de gestión académica con IA para academias preuniversitarias.
Proyecto integrador de Tecsup, curso Construcción y Pruebas de Software.

Umbral permite administrar una academia (sedes, cursos, horarios, matrículas), generar
contenido de práctica con inteligencia artificial y seguir el rendimiento de los alumnos
desde la web y desde una app móvil.

Guía completa de uso, perfiles, API, pruebas y paleta: [MANUAL.md](MANUAL.md).

## Estructura del repositorio

| Carpeta | Perfil | Tecnología |
|---|---|---|
| `admin/backend` | Administrador | Django, Django REST Framework, PostgreSQL |
| `admin/frontend` | Administrador | React, Vite |
| `backend` | Usuario (docente) | Spring Boot, Kotlin |
| `mobile` | Móvil (alumno, apoderado y docente) | Kotlin, Jetpack Compose, Material 3, MVVM |
| `landing` | Página de presentación | HTML, CSS y JavaScript |

## Panel de administración

### Requisitos
- Python 3.10 o superior
- Node.js 20 o superior
- PostgreSQL en ejecución

### Backend (`admin/backend`)

```bash
cd admin/backend
python3 -m venv ~/.venvs/umbral-admin
source ~/.venvs/umbral-admin/bin/activate
pip install -r requirements.txt
cp .env.example .env        # completa SECRET_KEY y los datos de la base de datos
python manage.py migrate
python manage.py runserver
```

La API queda en `http://127.0.0.1:8000/api/`. Los correos (por ejemplo, las contraseñas
temporales) se imprimen en la terminal mientras no se configure un servidor SMTP.

### Frontend (`admin/frontend`)

```bash
cd admin/frontend
npm install
cp .env.example .env        # VITE_API_URL apunta a la API del backend
npm run dev
```

El panel queda en `http://localhost:5173`.

### Datos de demostración

```powershell
Set-Location admin/backend
$env:UMBRAL_DEMO_PASSWORD = Read-Host 'Clave para las cuentas de demostración' -MaskInput
python manage.py cargar_demo
```

Crea una academia de ejemplo con sedes, cursos, horarios, docentes, alumnos, apoderados y
resultados de simulacros. Las cuentas nuevas usan el dominio `@demo.umbral.pe` y la
clave indicada mediante `UMBRAL_DEMO_PASSWORD`. El comando se puede ejecutar varias veces y conserva las claves existentes.

Con `DB_ENGINE=mariadb` y las variables `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y `DB_PASSWORD`
configuradas, carga los cursos y las preguntas para el Campus y Android desde la misma carpeta.

```powershell
python manage.py migrate --noinput
python manage.py cargar_practicas_admision
python manage.py cargar_asistencia_demo
```

La carga complementaria deja diez cursos para la academia demo, doce preguntas por nivel
en cada curso nuevo y las matrículas correspondientes para sus alumnos de prueba.
`cargar_asistencia_demo` agrega clases cerradas con presencias y ausencias de ejemplo
para esas cuentas. Las dos cargas se pueden repetir sin duplicar datos.

### Pruebas

```bash
cd admin/backend
python manage.py test
```

## Otras partes del proyecto

- La [portada de UMBRAL](http://127.0.0.1:5170/) enlaza los dos accesos web. Para
  servirla en Windows, ejecuta `Set-Location landing` y después
  `python -m http.server 5170 --bind 127.0.0.1`.
- [Gestión y familias](http://localhost:5173/) usa Django. En el mismo formulario
  ingresan administración y coordinación por la opción **Administrador**, y
  los apoderados por la opción **Apoderado**. Para abrir el frontend, ejecuta
  `npm.cmd run dev -- --host localhost --port 5173 --strictPort` en `admin/frontend`.
- El [Campus](http://127.0.0.1:5175/#acceso) y Android utilizan la API de Spring
  Boot para alumnos y docentes. Django y Spring leen la base compartida
  `umbral` cuando se habilitan los perfiles MariaDB de ambos servicios.

- La API del perfil Usuario está en `backend/`. Su guía de demostración está en
  `backend/GUIA_DEMOSTRACION.md`.
- La app móvil está en `mobile/` y se abre con Android Studio.

## Integrantes

- Lucas Inga Marin: perfil Administrador
- Sheila Aguirre Tejada: perfil Usuario
- Dario Maza Medina: perfil Móvil
