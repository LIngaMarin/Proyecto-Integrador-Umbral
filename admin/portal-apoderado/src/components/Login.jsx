import { useState } from 'react'
import { api, CLAVES } from '../api'
import './Login.css'

// Calendario decorativo de asistencia: o = asistió, t = tardanza, f = faltó (5 días por semana).
const DIAS = 'ootooofooootoooooftoooootooooo'

export default function Login({ onLogin }) {
  const [correo, setCorreo] = useState('')
  const [clave, setClave] = useState('')
  const [error, setError] = useState('')
  const [cargando, setCargando] = useState(false)

  const entrar = async (e) => {
    e.preventDefault()
    setError('')
    setCargando(true)
    try {
      const { data } = await api.post('/auth/login/', { username: correo, password: clave })
      if (data.rol !== 'APODERADO') {
        setError('Esta cuenta no es de apoderado. Si administras la academia, usa el panel de administración.')
        return
      }
      localStorage.setItem(CLAVES.token, data.access)
      localStorage.setItem(CLAVES.nombre, data.nombre)
      localStorage.setItem(CLAVES.cambiar, data.debe_cambiar_clave ? '1' : '')
      onLogin({ nombre: data.nombre, cambiar: !!data.debe_cambiar_clave })
    } catch (err) {
      setError(
        err.response?.status === 401
          ? 'Correo o contraseña incorrectos.'
          : 'No se pudo conectar con el servidor. Inténtalo de nuevo en unos minutos.',
      )
    } finally {
      setCargando(false)
    }
  }

  return (
    <div className="ap-login">
      <aside className="ap-escena">
        <div className="ap-fondo" aria-hidden="true">
          <div className="ap-luz" />
          <div className="ap-arco ap-arco-externo" />
          <div className="ap-arco ap-arco-interno">
            <div className="ap-dias">
              {[...DIAS].map((d, i) => (
                <span key={i} className={`ap-dia ap-dia-${d}`} style={{ '--d': `${i * 0.18}s` }} />
              ))}
            </div>
          </div>
        </div>
        <div className="ap-texto">
          <strong className="ap-marca"><svg className="marca-arco" viewBox="0 0 24 28" aria-hidden="true" focusable="false"><path d="M3.5 25V12a8.5 8.5 0 0 1 17 0v13" fill="none" stroke="currentColor" strokeWidth="2.6" strokeLinecap="round" /><path d="M0.5 26.5h23" stroke="#ffc83d" strokeWidth="3" strokeLinecap="round" /></svg> Umbral</strong>
          <h2>La asistencia de tus hijos, día por día.</h2>
          <p>Resultados de simulacros, calendario de los próximos y datos de contacto, en un solo lugar.</p>
        </div>
      </aside>

      <main className="ap-formulario">
        <form className="ap-caja" onSubmit={entrar}>
          <h1>Portal del apoderado</h1>
          <p>Consulta la asistencia y el avance de tus hijos.</p>
          <label>
            <span>Correo</span>
            <input
              type="email"
              value={correo}
              onChange={(e) => setCorreo(e.target.value)}
              autoComplete="username"
              required
            />
          </label>
          <label>
            <span>Contraseña</span>
            <input
              type="password"
              value={clave}
              onChange={(e) => setClave(e.target.value)}
              autoComplete="current-password"
              required
            />
          </label>
          {error && (
            <p className="error" role="alert">
              {error}
            </p>
          )}
          <button type="submit" disabled={cargando}>
            {cargando ? 'Ingresando...' : 'Ingresar'}
          </button>
        </form>
      </main>
    </div>
  )
}
