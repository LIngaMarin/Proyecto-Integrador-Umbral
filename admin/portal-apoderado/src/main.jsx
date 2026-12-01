const destino = new URL(import.meta.env.VITE_GESTION_URL || 'http://localhost:5173')
destino.searchParams.set('perfil', 'apoderado')
window.location.replace(destino)
