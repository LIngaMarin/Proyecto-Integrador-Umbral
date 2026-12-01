import { useState } from 'react'
import { api } from '../api'
import './Login.css'

const ROLES_PERMITIDOS = ['ADMIN', 'COORDINADOR']

// Cuadrícula decorativa de aulas y horarios: null = celda apagada, número = retraso (s) con que se enciende.
const CELDAS = [
  null, 0.4, null, null, 3.1, null,
  2.2, null, null, 5.4, null, 1.1,
  null, null, 4.3, null, 0, null,
  5.9, null, null, 2.8, null, null,
  null, 3.6, null, null, 1.7, null,
]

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
      const { data } = await api.post('/auth/login/', {
        username: correo,
        password: clave,
      })
      if (!ROLES_PERMITIDOS.includes(data.rol)) {
        setError('Este panel es solo para administradores y coordinadores.')
        return
      }
      localStorage.setItem('umbral_token', data.access)
      localStorage.setItem('umbral_nombre', data.nombre)
      localStorage.setItem('umbral_rol', data.rol)
      localStorage.setItem('umbral_cambiar', data.debe_cambiar_clave ? '1' : '')
      onLogin({ nombre: data.nombre, rol: data.rol, cambiar: !!data.debe_cambiar_clave })
    } catch (err) {
      setError(
        err.response?.status === 401
          ? 'Correo o contraseña incorrectos.'
          : 'No se pudo conectar con el servidor.',
      )
    } finally {
      setCargando(false)
    }
  }

  return (
    <div className="login">
      <aside className="login-escena">
        <div className="escena-fondo" aria-hidden="true">
          <div className="aulas">
            {CELDAS.map((c, i) => (
              <span
                key={i}
                className={c === null ? 'aula' : 'aula aula-viva'}
                style={c === null ? undefined : { '--d': `${c}s` }}
              />
            ))}
          </div>
          <div className="luz-amanecer" />
          {[0, 1, 2, 3, 4].map((i) => (
            <div key={i} className="arco" style={{ '--i': i }} />
          ))}
        </div>
        <div className="escena-texto">
          <strong className="escena-marca">Umbral</strong>
          <h2>Cada aula, en su lugar.</h2>
          <p>
            Sedes, aulas, ciclos, horarios, matrículas y asistencia de tu academia, en un solo
            panel.
          </p>
        </div>
      </aside>

      <main className="login-formulario">
        <form className="login-caja" onSubmit={entrar}>
          <div className="login-marca">
            <strong>Umbral</strong>
          </div>
          <h1>Ingresa a tu cuenta</h1>
          <p>Panel de administración de tu academia</p>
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
            <p className="errores-simple" role="alert">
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
