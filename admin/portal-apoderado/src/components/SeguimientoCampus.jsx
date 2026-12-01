import { useEffect, useState } from 'react'
import { api } from '../api'

const fecha = (iso) => new Intl.DateTimeFormat('es-PE', {
  dateStyle: 'medium', timeZone: 'America/Lima',
}).format(new Date(iso.length === 10 ? `${iso}T12:00:00-05:00` : iso))

export default function SeguimientoCampus({ hijo }) {
  const [datos, setDatos] = useState(null)
  const [error, setError] = useState(false)
  useEffect(() => {
    const control = new AbortController()
    api.get(`/mis-hijos/${hijo.id}/campus/`, { signal: control.signal })
      .then(({ data }) => setDatos(data))
      .catch(() => { if (!control.signal.aborted) setError(true) })
    return () => control.abort()
  }, [hijo.id])

  if (error) return <p className="error" role="alert">No se pudo cargar el seguimiento académico.</p>
  if (!datos) return <p role="status">Consultando el Campus…</p>

  return (
    <div className="seguimiento-hijo">
      <section className="tarjeta seguimiento-panel">
        <h2>Asistencia por curso</h2>
        {datos.cursos.length === 0 && <p className="suave">Todavía no hay cursos matriculados.</p>}
        <div className="seguimiento-cursos">
          {datos.cursos.map(({ id, nombre, clases }) => {
            const asistencias = clases.filter((c) => c.presente).length
            return <details key={id} className="seguimiento-acordeon" name="asistencia-hijo">
              <summary>{nombre}</summary>
              {clases.length ? <>
                <p>{asistencias} presentes · {clases.length - asistencias} ausencias</p>
                <ul>{clases.map((c) => <li key={c.id}>
                  <time dateTime={c.fecha}>{fecha(c.fecha)}</time>
                  <span className={c.presente ? 'estado presente' : 'estado falta'}>{c.presente ? 'Presente' : 'Ausente'}</span>
                </li>)}</ul>
              </> : <p className="suave">Sin clases cerradas en los últimos 30 días.</p>}
            </details>
          })}
        </div>
      </section>
      <section className="tarjeta seguimiento-panel">
        <h2>Horario semanal</h2>
        {datos.horario.length ? <ul className="seguimiento-registros">
          {datos.horario.map((h) => <li key={h.id}>
            <strong>{h.curso} · {h.dia}</strong>
            <span>{h.inicio}–{h.fin} · {h.aula} · Sección {h.seccion} · {h.docente}</span>
          </li>)}
        </ul> : <p className="suave">Aún no hay bloques programados.</p>}
      </section>
      <section className="tarjeta seguimiento-panel">
        <h2>Prácticas completadas</h2>
        {datos.rondas.length ? <ul className="seguimiento-registros">
          {datos.rondas.map((r) => <li key={r.tanda_id}>
            <strong>{r.tanda__curso_nombre} · {r.correctas}/{r.total} aciertos</strong>
            <time dateTime={r.tanda__fecha_fin}>{fecha(r.tanda__fecha_fin)}</time>
          </li>)}
        </ul> : <p className="suave">Aún no hay prácticas completadas.</p>}
      </section>
      {datos.avisos.length > 0 && <section className="tarjeta seguimiento-panel">
        <h2>Avisos de clase</h2>
        <ul className="seguimiento-registros">{datos.avisos.map((a) => <li key={a.id}>
          <strong>{a.descripcion}</strong><time dateTime={a.fecha}>{fecha(a.fecha)}</time>
        </li>)}</ul>
      </section>}
    </div>
  )
}
