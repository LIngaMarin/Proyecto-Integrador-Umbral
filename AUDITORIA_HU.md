# Auditoría de historias de usuario (HU) de Umbral

Revisión del 01/12/2026 sobre `main`, contrastando el documento del proyecto (HU 1 a 65 y
sus tareas) con el código. Primera versión sobre el commit `205fe70`. Esta versión está
actualizada con los commits de la misma fecha (`6015e8e` … `bc6847c`).

**Importante:** estos cambios se escribieron sin compilar, porque en el entorno de trabajo no
había Java 25, Maven con red ni Android SDK. Los estados de abajo suponen que pasan
`./mvnw test` y la compilación en Android Studio. Si algo falla, el estado de esa HU baja.

**Estados:**
- **Hecho:** existe con pantalla o endpoint y tiene pruebas.
- **Parcial:** existe, pero no cumple todo lo que pide la HU.
- **Falta:** no está en el código.

## Resumen

| Perfil | Responsable | Hecho | Parcial | Falta |
|---|---|---|---|---|
| Administrador (HU 1–17) | Lucas | 17 | 0 | 0 |
| Usuario: docente (HU 18–33, 39, 41, 42) | Sheila | 16 | 3 | 0 |
| Usuario: apoderado (HU 34–38, 40) | Lucas | 5 | 1 | 0 |
| Móvil (HU 43–65) | Darío | 13 | 6 | 4 |

Antes de estos cambios el resultado era: docente 9/4/6 y móvil 9/5/9 (Hecho/Parcial/Falta).

## Correcciones a la primera versión

- **La app sí usa Spring por defecto.** `USAR_DEMO` es `false`, salvo que se compile con
  `-PumbralDemo=true`. En la primera versión decía que la app funcionaba con datos de demostración.
- **Spring ya tenía más rutas compatibles de las 7 contadas:**
  - tandas de práctica;
  - cuenta;
  - asistencia del alumno;
  - simulacros del alumno y del hijo;
  - horario del hijo;
  - actividad de prácticas del docente.
- **Las rutas que de verdad fallaban con Spring eran cuatro:**
  - comparativo, que rompía la pantalla Progreso;
  - dudas del docente;
  - alumnos de la sección;
  - avisos del apoderado.

  Las cuatro ya están conectadas.
- **La pestaña Práctica usa tandas reales con Spring.** La pantalla de práctica antigua
  (semana, temas, favoritas y dificultad) solo aparece en modo demo y lleva el aviso
  "DEMO · Datos de demostración".

## Qué se agregó

### Spring

- **IA con respaldo** (`AsistenteIA`):
  - Llama a Gemini si existe `GEMINI_API_KEY`. El modelo se elige con `GEMINI_MODEL`
    (por defecto `gemini-2.5-flash`).
  - Sin clave, o si la respuesta no es válida, usa la regla verificable de antes.
  - Toda respuesta de la IA se valida antes de guardarse:
    - en las variantes, la respuesta correcta debe ser una de las opciones;
    - en el solucionario, el último paso debe llegar a la respuesta registrada.
- **HU 23:** tabla `decisiones_pregunta` y ruta `GET /api/docente/preguntas/historial`.
  Filtros: decisión, tema, desde y hasta.
- **HU 24 y 26:**
  - Plantilla CSV y ruta `POST /api/docente/secciones/{s}/simulacros/{sim}/resultados`.
    Valida cada fila e informa los errores por número de fila. Si se importa otra vez,
    actualiza en vez de duplicar.
  - Ruta `PUT /api/docente/resultados/{id}` para corregir. Devuelve los temas débiles recalculados.
- **HU 29:** `GET /api/docente/preguntas/{id}/errores-comunes`.
  - Cuenta solo el primer intento de cada alumno.
  - Explica los errores con Gemini, o con un resumen basado en los datos si no hay clave.
  - Si la pregunta tiene un solucionario en borrador, guarda ahí la explicación.
- **HU 39 y 42:** tareas programadas con correo (usan el mismo SMTP del resumen semanal).
  - Recordatorios de simulacro: `POST/GET/DELETE /api/docente/recordatorios`.
  - Aviso al docente 30 minutos antes de su clase, con hora, aula y sede (una vez por día).
  - Ruta `GET /api/docente/proxima-clase`.
- **Rutas para la app:**
  - QR firmado que vence a los 120 s (HU 43 y 62);
  - simulacro con cronómetro corregido en el servidor (HU 49);
  - comparativo anónimo, que oculta el promedio si hay menos de 3 compañeros con datos (HU 64);
  - alumnos del docente (HU 55);
  - duda con foto: JPEG o PNG de hasta 2 MB, revisando la firma real del archivo (HU 59).
- **Pruebas:**
  - `IaRespaldoUnitTests` (IA falsa: respuesta válida, inválida y sin respuesta);
  - `MovilDocenteHttpTests` (10 escenarios por HTTP con JWT, incluidos los permisos entre docentes y alumnos).

### App móvil (Kotlin)

- **Conectado a Spring:**
  - las dudas del docente, agrupadas; la respuesta se envía al grupo;
  - los alumnos de la sección;
  - los avisos del apoderado, leídos de las notificaciones de cada hijo;
  - el comparativo.
- **Pestaña "Más" del alumno:**
  - marcar asistencia con QR, con el escáner de Google Play services y la opción de pegar el código;
  - simulacro con cronómetro;
  - mis dudas con foto, de cámara o galería, y su estado;
  - agenda.
- **Docente:** botón "Tomar asistencia con QR" en Hoy. Abre una clase y muestra un QR que se renueva solo.
- **Modo demo:** cada pantalla nueva tiene una versión sin servidor (`ServiciosMovilDemo`)
  con el aviso visible "DEMO".
- **Pruebas:** `ServiciosMovilTest` cubre el simulacro (incluida la entrega automática al
  acabarse el tiempo), el QR y las dudas.

### Campus web

- Nueva vista **Gestión académica** del docente:
  - historial del banco;
  - importar, ver y corregir resultados;
  - errores comunes;
  - recordatorios;
  - próxima clase.

## Perfil Administrador (Lucas, Django)

Revisado contra el código real de `admin/backend` (283 tests en verde antes de los cambios, 286 después). Se corrigió un hueco de seguridad en HU 1/2: sedes, aulas, ciclos y cursos no exigían sesión (ahora lectura admin/coordinador, escritura solo admin).

| HU | Tema | Estado | Evidencia y observaciones |
|---|---|---|---|
| 1 | Infraestructura (sedes, aulas, ciclos, cursos) | Hecho | CRUD + panel + pruebas; permisos por rol y tests 401/403 agregados |
| 2 | Usuarios y roles | Hecho | Login JWT, permisos por rol |
| 3 | Horarios con conflictos | Hecho | Detección de aula, docente y sección |
| 4 | Matrícula | Hecho | Valida cupo y duplicados; las credenciales salen por consola hasta configurar `EMAIL_*` en `.env` (ver `.env.example`) |
| 5 | Rendimiento por salón | Hecho | `rendimiento.py` |
| 6 | Temas con más errores | Hecho | Gemini con `GEMINI_API_KEY`; sin clave, resumen básico |
| 7 | Comparar simulacros | Hecho | `comparacion.py` |
| 8 | Panel de indicadores | Hecho | `dashboard.py` |
| 9 | Logo | Hecho | Se guarda en `media/` |
| 10 | Colores de marca | Hecho | `marca.py` |
| 11 | Vista previa de marca | Hecho | Borrador y publicar |
| 12 | Festivos | Hecho | Se excluyen del cálculo de clases |
| 13 | Apoderados | Hecho | Vínculo con hijos y acceso restringido |
| 14 | Restablecer contraseña | Hecho | Contraseña temporal y cambio obligatorio |
| 15 | Carga masiva Excel | Hecho | `importar_alumnos.py` |
| 16 | Auditoría | Hecho | Middleware + consulta con filtros |
| 17 | IA: activar y límite | Parcial | Contador mensual por docente (Spring aún no lo consulta) |

## Perfil Usuario: docente (Sheila)

| HU | Tema | Estado | Evidencia y qué falta |
|---|---|---|---|
| 18 | Subir boletín con IA | Parcial | PDF de texto con formato fijo. Falta foto, OCR y extracción con Gemini |
| 19 | Variantes con IA | Hecho | Gemini con validación; respaldo con la regla de ecuación lineal. `IaRespaldoUnitTests` |
| 20 | Revisar, editar y aprobar | Hecho | Sin cambios |
| 21 | Rechazar con motivo | Hecho | Ahora además queda en el historial |
| 22 | Banco por tema y dificultad | Hecho | Sin cambios |
| 23 | Historial de aprobadas/rechazadas | Hecho | `decisiones_pregunta` + endpoint con filtros + vista en el campus + pruebas |
| 24 | Importar resultados de simulacro | Hecho | Plantilla CSV, validación por fila, informe de errores, vista en el campus |
| 25 | Temas débiles | Hecho | Sin cambios |
| 26 | Corregir resultado importado | Hecho | `PUT /api/docente/resultados/{id}` recalcula temas débiles; prueba HTTP |
| 27 | Resumen semanal por correo | Hecho | Sin cambios |
| 28 | Solucionario | Hecho | Gemini con verificación de la respuesta final; respaldo con la regla |
| 29 | Explicación de errores comunes con IA | Hecho | Consulta de errores frecuentes + Gemini o resumen sin clave + vista |
| 30 | Aprobar solucionario | Hecho | La verificación automática ahora también aplica a la IA |
| 31 | Dudas agrupadas | Parcial | Agrupa por pregunta o tema con una regla; no usa IA |
| 32 | Responder una duda agrupada | Hecho | También desde la app |
| 33 | Marcar duda como resuelta | Hecho | Sin cambios |
| 39 | Recordatorios de simulacro | Hecho | Modelo, endpoint, tarea cada minuto, correo, formulario en el campus, prueba |
| 41 | Exportar PDF de rendimiento | Hecho | Sin cambios |
| 42 | Recordatorio de próxima clase | Parcial | Correo al docente con hora y aula, con pruebas de la selección. Falta el push (ver trabajo futuro) |

## Perfil Usuario: apoderado (Lucas, portal web)

| HU | Tema | Estado | Evidencia y observaciones |
|---|---|---|---|
| 34 | Asistencia del hijo | Hecho | Sin cambios |
| 35 | Resultados de simulacros | Hecho | Sin cambios |
| 36 | Aviso de inasistencia | Parcial | Se ve en el portal y ahora en la app (Avisos); falta correo o push |
| 37 | Datos de contacto | Hecho | Sin cambios |
| 38 | Reporte periódico | Hecho | Sin cambios |
| 40 | Calendario de simulacros | Hecho | Sin cambios |

## Perfil Móvil (Darío)

| HU | Tema | Estado | Evidencia y qué falta |
|---|---|---|---|
| 43 | Asistencia por QR y aviso al apoderado | Parcial | QR firmado con vencimiento, registro idempotente y aviso al apoderado en Avisos. Falta el push con Firebase |
| 44 | Respuesta y solucionario | Hecho | Tandas + solucionario de Spring |
| 45 | Push al docente por duda con foto | Falta | Trabajo futuro (Firebase) |
| 46 | Práctica de la semana | Parcial | Con Spring se practica por curso y dificultad (tandas), no por temario semanal |
| 47 | Progreso semanal | Hecho | `alumno/progreso` |
| 48 | Práctica por tema | Parcial | Las tandas eligen curso y dificultad; la lista por tema solo existe en demo |
| 49 | Simulacro con cronómetro | Hecho | Spring arma y corrige; la app cuenta el tiempo y entrega sola; pruebas en ambos lados |
| 50 | Push de pregunta nueva | Falta | Trabajo futuro (Firebase) |
| 51 | Favoritas | Parcial | Solo en demo y Room; Spring no las guarda |
| 52 | Temas débiles tras cada simulacro | Hecho | El simulacro guarda sus respuestas en `respuestas_practica`, que alimenta `alumno/temas-debiles` (cuenta el primer intento de cada pregunta) |
| 53 | Explicación con IA | Parcial | El solucionario puede venir de Gemini (HU 28), pero no hay botón "Explícame" con IA para el alumno |
| 54 | Docente: clases de hoy | Hecho | `api/horario` |
| 55 | Docente: alumnos de la sección | Hecho | `GET /api/docente/alumnos` con % de asistencia; prueba de que no muestra otras secciones |
| 56 | Horario del alumno | Hecho | `api/horario` |
| 57 | Aviso antes de la clase | Falta | El alumno no recibe aviso; el docente sí recibe correo (HU 42). Trabajo futuro (push) |
| 58 | Historial de notas | Hecho | `alumno/simulacros` y resultados |
| 59 | Foto como duda | Hecho | Cámara o galería, compresión a menos de 2 MB, validación de tipo real, solo la ven el alumno y su docente |
| 60 | Estado de la duda | Hecho | Lista "Mis dudas" con Pendiente, Respondida o Resuelta y la respuesta |
| 61 | Aviso cuando responden la duda | Falta | Trabajo futuro (Firebase); el estado sí se ve en la app |
| 62 | Confirmación de asistencia por QR | Hecho | Confirmación y mensajes para QR vencido (410), clase cerrada (409) y sin matrícula (403); pruebas |
| 63 | Dificultad de la pregunta | Parcial | Solo en demo y Room; Spring no guarda la calificación |
| 64 | Comparativo anónimo | Hecho | Promedio de sección solo con 3 o más compañeros; prueba de que no expone a otros |
| 65 | Modo offline | Parcial | Caché de lectura con Room; no sincroniza respuestas hechas sin conexión |

## Trabajo futuro: notificaciones push con Firebase (HU 43, 45, 50, 57, 61)

No se implementaron. Agregar el plugin `google-services` sin el archivo
`google-services.json` rompe la compilación de la app. Además, ese archivo tiene una clave
de API y no debe subirse al repositorio. Mientras tanto, la app muestra los avisos dentro de
la propia app (pantalla Avisos y estado de las dudas) y el servidor envía correos (HU 39 y 42).

Plan para completarlo:

1. **Firebase:** crear el proyecto y descargar `google-services.json` a `mobile/app/`.
   Ya está en `.gitignore` y no debe subirse.
2. **App:** agregar `firebase-messaging` y un `FirebaseMessagingService`.
   - Al iniciar sesión, enviar el token a `POST /api/dispositivos`.
   - En Android 13 o superior, pedir el permiso `POST_NOTIFICATIONS`.
3. **Spring:**
   - Agregar la tabla `dispositivos(perfil_id, token, actualizado)`.
   - Enviar con Firebase Admin SDK usando una cuenta de servicio en una variable de entorno, nunca en el repositorio.
   - Avisar a quien corresponda en estos puntos del código, que ya existen:

| HU | Momento | A quién | Dónde |
|---|---|---|---|
| 43 | Asistencia confirmada por QR | Apoderado | `AsistenciaQrService.registrar` |
| 45 | Duda nueva con foto | Docente | `DudaFotoService.registrar` |
| 50 | Pregunta aprobada | Alumnos de la sección | `BancoPreguntasService.editarYAprobar` |
| 57 | Clase próxima | Alumnos | `RecordatorioService.enviarAvisosDeClase` |
| 61 | Duda respondida | Alumno | `RespuestaGrupoService.responder` |

## Cómo probar

- **Spring:** en `backend/`, ejecutar `./mvnw test`.
- **Spring con Gemini:** ejecutar con la variable de entorno `GEMINI_API_KEY` definida. Sin ella se usa el respaldo.
- **App:** en Android Studio, Sync y Run. Para usarla sin servidor, compilar con `-PumbralDemo=true`.
- **Probar el QR en el emulador:**
  1. El docente toca "Copiar código" en su pantalla de QR.
  2. El alumno lo pega en Más › Marcar asistencia.
- **Campus:** en `frontend/`, ejecutar `npm run dev` y, como docente, entrar a Gestión académica.
