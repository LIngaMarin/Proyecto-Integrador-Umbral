export { api } from '../../frontend/src/api'

export const CLAVES = {
  token: 'portal_token',
  nombre: 'portal_nombre',
  cambiar: 'portal_cambiar',
}

export const cerrarSesionLocal = () => {
  Object.values(CLAVES).forEach((clave) => localStorage.removeItem(clave))
}
