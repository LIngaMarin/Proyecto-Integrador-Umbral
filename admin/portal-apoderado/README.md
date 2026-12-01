# Portal del apoderado

La vista para apoderados forma parte de [UMBRAL · Gestión y familias](http://localhost:5173/?perfil=apoderado).
Se ejecuta desde `admin/frontend` y usa su conexión con Django. La entrada
anterior redirige a esa misma página. Si publicas la redirección en otro
entorno, configura `VITE_GESTION_URL` con la URL del portal unificado.

## Cuenta de prueba

Después de `python manage.py cargar_demo` (ver el README de la raíz) puedes entrar con
`rosa.mamani@demo.umbral.pe` y la clave que usaste en `UMBRAL_DEMO_PASSWORD` al crear esa cuenta.
El portal requiere el rol Apoderado.
