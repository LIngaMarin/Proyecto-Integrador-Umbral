// Direcciones de cada acceso. Es lo único que hay que tocar para conectar la
// portada con las demás piezas del proyecto: si una dirección queda vacía, la
// puerta se muestra como "Próximamente".
window.UMBRAL = {
  entradas: {
    // Gestión y familias comparten un solo portal con API Django.
    admin: 'http://localhost:5173',
    // Campus web de docentes y alumnos (rama `web`, carpeta frontend/).
    // Se levanta con: npm run dev -- --port 5175
    campus: 'http://127.0.0.1:5175/#acceso',
  },
}
