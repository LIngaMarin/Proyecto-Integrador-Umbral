import { useEffect, useState } from 'react'
import { api } from '../api'
const INDICADORES = [
  { clave: 'sedes_activas', etiqueta: 'Sedes activas' },
  { clave: 'aulas_activas', etiqueta: 'Aulas activas' },
  { clave: 'ciclos_activos', etiqueta: 'Ciclos activos' },
  { clave: 'cursos_activos', etiqueta: 'Cursos activos' },
  { clave: 'docentes_activos', etiqueta: 'Docentes activos' },
  { clave: 'alumnos_matriculados', etiqueta: 'Alumnos matriculados' },
]

const ACCESOS = [
  ['usuarios', 'Usuarios', 'Registra y actualiza a docentes, alumnos y otros perfiles.'],
  ['matriculas', 'Matrículas', 'Administra los cursos y secciones de tus alumnos.'],
  ['horarios', 'Horarios', 'Organiza los bloques y la disponibilidad de aulas.'],
]

export default function Dashboard({ onAbrir, esAdministrador }) {
  const [datos, setDatos] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api
      .get('/dashboard/')
      .then((r) => setDatos(r.data))
      .catch(() => setError('No se pudieron cargar los indicadores.'))
  }, [])

  if (error) return <p className="error">{error}</p>
  if (!datos) return <p>Cargando indicadores...</p>

  return (
    <section>
      <header className="gestion-portada"><img src="/umbral-estudio.webp" alt="" />
        <div><h1>Tu academia, de un vistazo.</h1><p>Revisa la actividad de tus sedes, cursos y matrículas.</p></div>
      </header>
      <h2>Panel de indicadores</h2>
      <div className="tarjetas">
        {INDICADORES.map((i) => (
          <div key={i.clave} className="tarjeta">
            <span className="tarjeta-valor">{datos[i.clave]}</span>
            <span className="tarjeta-etiqueta">{i.etiqueta}</span>
          </div>
        ))}
      </div>
      <h2 className="gestion-subtitulo">Accesos frecuentes</h2>
      <div className="gestion-accesos">
        {ACCESOS.filter(([clave]) => esAdministrador || clave !== 'usuarios').map(([clave, titulo, detalle]) => (
          <button type="button" key={clave} onClick={() => onAbrir(clave)}>
            <strong>{titulo} <span aria-hidden="true">↗</span></strong><span>{detalle}</span>
          </button>
        ))}
      </div>
    </section>
  )
}
