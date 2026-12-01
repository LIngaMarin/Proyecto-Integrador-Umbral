# Integración del backend web con administración

Actualización HU41 (04/11/2026): la descarga PDF antes referida como HU39 se amplió con plantilla A4 y consulta previa en `GET /api/docente/secciones/{id}/rendimiento`. Esta consulta y la ruta `.pdf` admiten `simulacroId` opcional, verifican la sección del docente y comparten datos e indicadores. No se cambian esquemas ni rutas existentes. El contrato completo y las pruebas actuales están en `../CIERRE_SPRINT3_WEB.md`.

El backend Kotlin lee el contrato de `origin/feature/lucas-base-django`, commit
`5afd48c`: `auth_user`, `adm_perfil`, `adm_matricula`, `adm_seccion`, `adm_horario`,
`adm_apoderado`, `adm_apoderado_hijos` y `adm_simulacro`. No crea ni modifica esas
tablas en el perfil PostgreSQL. Se necesita acceso de lectura al esquema Django
en el datasource configurado. Si no está disponible, las operaciones protegidas
devuelven 503; no conceden permisos por defecto.

`Authorization: Bearer <access token>` de Django SimpleJWT, HS256, con `user_id`,
`token_type=access` y `exp`. Configurar `UMBRAL_JWT_SECRET` en el entorno con la
clave de firma de Django (al menos 32 bytes); nunca en Git. Sin esta configuración
se genera una clave efímera y los tokens de Django no serán aceptados. El endpoint
`POST /api/auth/login` también emite tokens compatibles. Los roles se leen de la base,
no del cuerpo ni de claims controlados por el cliente. `Actor.id` es `Perfil.id`,
no `auth_user.id`. Los identificadores docentes existentes deben referir perfiles.

Actualización 04/11/2026: se añadió `POST /api/auth/login` con usuario/correo y contraseña. Reutiliza hashes Django BCrypt-SHA256 o PBKDF2-SHA256 y emite access tokens compatibles con la verificación existente; no modifica usuarios de producción. La portada web gestiona el acceso automáticamente. Las instrucciones actuales y el inventario ampliado están en `../ENTREGA_LOGIN_Y_DISENO.md`; la referencia anterior a ausencia de un emisor/login describe la entrega previa.

Un alumno puede responder preguntas aprobadas de docentes con horario activo
en una sección activa en que tiene matrícula activa. El catálogo sigue público
y no contiene respuestas. Se califica una sola respuesta por alumno y pregunta. Un reenvío devuelve la
evaluación original. El historial muestra la primera respuesta incluso si la
base contiene reenvíos de versiones anteriores.

Para clientes autenticados, `GET /api/alumno/practicas/preguntas?tema=Algebra&dificultad=FACIL`
requiere rol ALUMNO y limita el catálogo a docentes con horario activo en una
sección activa donde ese perfil mantiene una matrícula activa. Usa el ID de
`adm_perfil`, no el ID de `auth_user`, y aplica la misma relación que el registro
de intentos. Devuelve el DTO público sin respuesta correcta ni datos de revisión;
si el alumno no tiene secciones habilitadas, devuelve `[]`. El catálogo público
`GET /api/practicas/preguntas` conserva su comportamiento global.

Ejemplo para campus o Android:

```http
GET /api/alumno/practicas/preguntas?tema=Algebra&dificultad=FACIL
Authorization: Bearer <access-token>
```

```json
[
	{
		"id": 12,
		"enunciado": "Resuelve 2x + 6 = 14",
		"tema": "Algebra",
		"dificultad": "FACIL",
		"opciones": ["2", "4"]
	}
]
```

El cliente registra cada selección en `POST /api/practicas/respuestas`, consulta
su historial en `GET /api/practicas/respuestas` y solo obtiene el solucionario
aprobado mediante `GET /api/practicas/preguntas/{id}/solucionario` después de
tener un intento propio persistido.

HU 27: `GET /api/practicas/preguntas/{id}/solucionario` exige rol ALUMNO,
matrícula vigente y al menos una respuesta propia persistida. Retorna únicamente
soluciones APROBADO de preguntas APROBADA; BORRADOR devuelve 404 y el acceso
anticipado 403. El intento puede ser incorrecto. Las rutas docentes originales
también exigen rol DOCENTE y propiedad de la pregunta o acceso a la sección,
para impedir que un alumno lea respuestas a través del banco docente.

HU 28 (regla provisional pendiente de criterios Scrum): agrupación por docente,
sección y pregunta; sin pregunta, por docente, sección y tema normalizado
(minúsculas, espacios y tildes). No es similitud semántica ni IA. Las dudas de
distintas secciones no se mezclan. El alumno solo consulta sus propias dudas;
el docente solo sus agrupaciones de secciones activas asignadas. Una carrera al
crear por primera vez un grupo produce 409 reintentable y no pierde datos.

HU 29: respuesta docente inmutable por lote de dudas pendientes sin respuesta.
Se guarda el vínculo `dudas.respuesta_id` dentro de la misma transacción. Las
dudas posteriores necesitan una nueva respuesta; no heredan la anterior.
Sin dudas elegibles devuelve 409. El alumno consulta la respuesta de su propia
duda; el docente consulta el historial de respuestas de su agrupación.

HU 30 (política provisional): el alumno propietario o el docente asignado pueden
resolver una duda que ya tenga respuesta. Una segunda resolución es idempotente.
Se filtra por PENDIENTE/RESUELTA; otros valores producen 400. El historial guarda
REGISTRADA, RESPONDIDA y RESUELTA con actor y fecha; V7 recupera fechas de dudas
y respuestas existentes. No se borran dudas ni se sobrescriben eventos.

HU 38: el apoderado consulta simulacros de cursos de las matrículas activas del
hijo vinculado, usando `adm_simulacro` de Lucas. Se excluyen simulacros cancelados
y secciones inactivas, se eliminan duplicados y se ordena por fecha/id. `desde`
e `hasta` son inclusivos; sin desde se usa hoy en Lima y sin hasta no hay límite
superior. El modelo administrativo solo tiene fecha, por lo que no se inventa
una hora. No se crean nuevas tablas ni se duplican calendarios.

HU 39: PDF descargable de una sección del docente, usando resultados persistidos
en `resultados_simulacro` y reutilizando `SimulacroService` para temas débiles.
Incluye número de resultados, alumnos distintos, promedio por resultado y detalle.
Sin datos produce un PDF válido que lo indica. Solo cifras almacenadas, sin
generación aleatoria. PDFBox verifica apertura, extracción de texto y renderizado
en las pruebas. La fuente estándar conserva español; caracteres no representables
se muestran como `?`. La descarga tiene `Cache-Control: no-store`.

HU 23 (horario y métricas pendientes de validación Scrum): semana anterior
completa, lunes 00:00 inclusive a lunes siguiente exclusivo, zona America/Lima.
Se cuentan preguntas creadas, su estado aprobado actual, intentos/aciertos y
alumnos de práctica, dudas registradas, respuestas agrupadas y resoluciones.
No se usa `resultados_simulacro` para métricas semanales porque no tiene fecha.
El endpoint devuelve estadísticas propias del docente, sin parámetro docenteId.

La tarea prepara un resumen persistido por docente/semana; cron inicial lunes
08:00 de Lima. Variables `UMBRAL_RESUMEN_CRON`, `UMBRAL_RESUMEN_ZONA`,
`UMBRAL_RESUMEN_REINTENTO_MS` (900000), `UMBRAL_RESUMEN_MAX_INTENTOS` (3).
Los reintentos recuperan la última semana si el servicio estaba apagado el lunes.
La restricción única y el bloqueo de fila evitan duplicar tareas simultáneas.
No se reenvían registros ENVIADO/SIMULADO; los fallos quedan en ERROR con contador.
SMTP no garantiza entrega exactamente una vez ante una caída después de enviar
y antes de confirmar la transacción. `ENVIADO` significa aceptado por SMTP,
no confirmación de recepción en la bandeja del destinatario.

Normal: envío desactivado por defecto. Activar `UMBRAL_RESUMEN_ENABLED=true` y
configurar `UMBRAL_SMTP_HOST`, `UMBRAL_SMTP_FROM`, opcionalmente PORT (587),
USERNAME, PASSWORD y STARTTLS (true). Usar la clave compartida JWT por entorno.
Demo/test: el bean de correo es siempre simulado, incluso si hay variables SMTP;
guarda estado SIMULADO. No abre conexiones SMTP ni manda correos reales.

H2 se activa únicamente con los perfiles Maven `demo` y Spring `demo`. Las
tablas académicas ficticias de `db/identity-demo` solo se ejecutan en demo/test;
no son migraciones del esquema Django real. Las direcciones `example.invalid`
son datos de prueba. Para ejecutar pruebas: `mvnw.cmd -B test` con JDK >=25.

Pendiente contrastar criterios Scrum: `SITES10.pdf` corresponde a Aforo Light,
no a UMBRAL. Las reglas de este contrato implementan el alcance del mensaje
de Sheila del 27/10/2026 y deben validarse con el equipo antes del despliegue.

## Conectar Android con Django y Spring Boot en local

La app Android y el campus llaman a Spring Boot por HTTP. Django administra
usuarios, matrículas y horarios en PostgreSQL. Spring Boot lee esos datos y
guarda los intentos de práctica en sus propias tablas.

1. Crea una base PostgreSQL de desarrollo y aplica `python manage.py migrate`
   desde `admin/backend` de la rama `main`. Para probar con datos ficticios,
   ejecuta también `python manage.py cargar_demo` allí.
2. En la rama `web`, define estas variables para ejecutar Spring Boot:

   | Variable | Ejemplo local |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `integrado` |
   | `UMBRAL_DB_URL` | `jdbc:postgresql://127.0.0.1:5432/umbral_admin?currentSchema=umbral_web,public` |
   | `UMBRAL_DB_USERNAME` | Usuario PostgreSQL de desarrollo |
   | `UMBRAL_DB_PASSWORD` | Contraseña local de ese usuario |

   Usa JDK 25 y ejecuta `bash ./mvnw spring-boot:run` desde `backend/`.
   En Windows, usa `.\mvnw.cmd spring-boot:run`. Flyway administra `umbral_web`
   y JDBC busca las tablas de Django en `public`. La primera ejecución debe tener
   permisos para crear el esquema, o un esquema vacío ya creado por el administrador.
   Este perfil es para instalaciones nuevas en el esquema dedicado. Si ya tienes
   datos de Spring Boot en `public`, conserva tu perfil actual hasta migrarlos.

3. Abre `mobile/` de `mobiles` o del `main` que ya incluye la app Retrofit.
   En `mobile/app/build.gradle.kts`, usa `USAR_DEMO=false` y conserva
   `API_URL=http://10.0.2.2:8080/` si Spring Boot corre en la misma máquina que el
   emulador. Sincroniza Gradle, vuelve a ejecutar la app e inicia sesión con una
   cuenta de alumno configurada en Django. Una API ubicada en otra máquina
   necesita una dirección accesible desde el emulador.

Android puede enviar `{ "correo": "...", "clave": "..." }` a
`POST /api/auth/login`. La respuesta incluye `token` y
`usuario: { id, nombre, rol }` para Retrofit, junto con los campos que consume
el campus. Con ese token, la pantalla inicial del alumno consulta `GET /api/horario`,
`GET /api/alumno/progreso` y `GET /api/alumno/temas-debiles`. Las asignaciones
activas se leen de Django y los indicadores usan los intentos de Spring Boot.
El contrato de práctica de Android aún necesita adaptarse para que la corrección
y el solucionario se consulten después de responder, usando el flujo del campus.

### Práctica de 10 preguntas (Campus integrado)

El Campus muestra los cursos con matrícula activa y pide curso y nivel. Spring
Boot crea una sola práctica activa por alumno y guarda su curso, nivel, orden,
respuestas y finalización en PostgreSQL. La página recupera la pregunta pendiente
al volver a entrar. Las preguntas ya respondidas quedan fuera de futuras prácticas.
El banco actual asocia cada pregunta a un docente. La selección usa los docentes
del curso asignados a la sección activa del alumno.

La práctica requiere diez preguntas aprobadas y nuevas para el alumno. El script
`backend/scripts/practicas-demo-postgresql.sql` carga 120 preguntas ficticias por
nivel para cada curso de demostración: Matemática, Física, Química y Comunicación.
Ejecuta el archivo en pgAdmin sobre la base integrada después de las migraciones.
Las preguntas incluyen cuatro opciones y un solucionario. El script preserva
las preguntas y respuestas existentes. Cuando se agota un banco, un docente
puede publicar preguntas nuevas; cada estudiante consume su propio banco.

### Preparación de la demostración sin pgAdmin

Con Django y Spring Boot configurados para la misma base PostgreSQL:

1. Ejecuta `python manage.py migrate` y `python manage.py cargar_demo` en
   `admin/backend`, con la versión que prepara los simulacros semanales.
   El comando registra nueve fechas semanales de demostración por curso.
2. Antes de iniciar Spring Boot con el perfil `integrado`, configura
   `$env:UMBRAL_CARGAR_BANCO_DEMO = 'true'` en PowerShell. Flyway prepara
   el esquema y el arranque carga el banco de los cuatro cursos mediante los
   perfiles de docentes demo que creó Django. Puedes repetir el arranque con
   esta opción y mantener las preguntas y respuestas registradas.
3. Como alumno, abre **Prácticas**, **Asistencia** y **Simulacros**. Una
   tanda terminada devuelve `revision` con el estado de sus diez respuestas.
   La asistencia diaria procede de Django.
4. Como docente, abre **Clases y asistencia → Ver asistencia → Registrar
   presente** para marcar la asistencia de una clase. En **Consultas
   académicas**, envía una respuesta al grupo y abre **Ver preguntas
   relacionadas → Marcar como resuelta**. El alumno también puede cerrar su
   consulta cuando lea la respuesta.

La asistencia diaria de Django y la asistencia por clase de Spring Boot
tienen granularidades distintas. Ambas se guardan en PostgreSQL. Android
en modo servidor comparte las prácticas si apunta al mismo Spring Boot.

### Actividad de prácticas y banco de Comunicación

- **Docente → Resultados** abre la semana en curso en la zona horaria de Lima.
  El selector acepta cualquier día del período y consulta su lunes. La lista
  nominal incluye alumnos con matrícula activa en secciones del docente y
  respuestas a preguntas de su autoría.
- **Apoderado → Prácticas** muestra los totales de las cuentas vinculadas.
- El banco integrado contiene 20 preguntas nuevas por nivel de Comunicación.
  Activa `UMBRAL_CARGAR_BANCO_DEMO=true` al arrancar Spring Boot para
  incorporarlas a una base existente. Las tandas nuevas mezclan habilidades y
  omiten la plantilla antigua del docente de demostración. Las tandas ya
  iniciadas y sus respuestas conservan las preguntas que se les asignaron.

### Perfil, calendario y acceso local

- Flyway crea `umbral_web.contacto_campus`. El alumno, el docente y el
  apoderado pueden editar su propio teléfono e intereses en **Mi cuenta**.
  Los nombres, vínculos, cursos y docentes proceden de Django.
- Con `UMBRAL_CARGAR_BANCO_DEMO=true`, el arranque completa hasta tres
  fechas de simulacros por mes para los cuatro cursos de demostración.
  Considera el mes actual y los tres siguientes y conserva los eventos
  que ya figuran en la base. Los cursos de la academia fuera de la demo
  se programan desde su panel administrativo.
- El Campus apunta a `http://127.0.0.1:8080` por defecto. Si Vite no
  alcanza Spring Boot, devuelve `CAMPUS_API_UNREACHABLE` y registra el
  error de conexión en su terminal. Si Spring Boot arranca en otro puerto,
  define `UMBRAL_API_TARGET` antes de iniciar Vite.

### Matrículas creadas en Administración

Django crea el usuario, el perfil, el vínculo con el apoderado y la matrícula
en la misma base PostgreSQL que consulta el Campus. Spring Boot valida el hash
de Django en el acceso web y Android. El horario de alumno y docente se lee
en `GET /api/horario`. Para una cuenta apoderada, la ruta
`GET /api/apoderado/alumnos/{id}/horario` exige un vínculo activo.
