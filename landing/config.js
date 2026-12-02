// Direcciones de cada acceso. Es lo único que hay que tocar para conectar la
// portada con las demás piezas del proyecto: si una dirección queda vacía, la
// puerta se muestra como "Próximamente".
window.UMBRAL = {
  entradas: {
    // Gestión y familias comparten un solo portal con API Django.
    admin: window.location.hostname === '127.0.0.1' ? 'http://localhost:5173' : `${window.location.protocol}//${window.location.hostname}:5173`,
    // Campus web de docentes y alumnos (rama `web`, carpeta frontend/).
    // Se levanta con: npm run dev -- --port 5175
    campus: `${window.location.protocol}//${window.location.hostname === 'localhost' ? '127.0.0.1' : window.location.hostname}:5175/#acceso`,
  },
}
