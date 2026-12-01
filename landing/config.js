// Direcciones de cada acceso. Es lo único que hay que tocar para conectar la
// portada con las demás piezas del proyecto: si una dirección queda vacía, la
// puerta se muestra como "Próximamente".
window.UMBRAL = {
  entradas: {
    // Panel de administración (admin/frontend). API Django en http://127.0.0.1:8000
    admin: 'https://umbral-academia-admin.netlify.app',
    // Portal del apoderado (admin/portal-apoderado)
    apoderado: 'https://umbral-academia-apoderado.netlify.app',
    // Campus web de docentes y alumnos (rama `web`, carpeta frontend/).
    // Se levanta con: npm run dev -- --port 5175
    campus: 'https://umbral-academia-campus.netlify.app',
    // App móvil Android: página con los pasos para instalarla. Si hay un APK publicado, poner aquí su enlace.
    movil: 'movil.html',
  },
}
