import { useState } from 'react'
import { api } from '../api'
import './Login.css'

const PORTADA = import.meta.env.VITE_PORTADA_URL || 'http://127.0.0.1:5170'
const ACCESOS = [
  { id: 'gestion', nombre: 'Administrador', detalle: 'Gestión académica y coordinación' },
  { id: 'apoderado', nombre: 'Apoderado', detalle: 'Asistencia y resultados de tus hijos' },
]

export default function Login({ onLogin }) {
  const [correo, setCorreo] = useState('')
  const [clave, setClave] = useState('')
  const [error, setError] = useState('')
  const [cargando, setCargando] = useState(false)
  const [mostrarClave, setMostrarClave] = useState(false)
  const [perfil, setPerfil] = useState(() =>
    new URLSearchParams(location.search).get('perfil') === 'apoderado' ? 'apoderado' : 'gestion',
  )

  const entrar = async (e) => {
    e.preventDefault()
    setError('')
    setCargando(true)
    try {
      const { data } = await api.post('/auth/portal/', {
        username: correo,
        password: clave,
        perfil,
      })
      localStorage.setItem('umbral_token', data.access)
      localStorage.setItem('umbral_nombre', data.nombre)
      localStorage.setItem('umbral_rol', data.rol)
      localStorage.setItem('umbral_cambiar', data.debe_cambiar_clave ? '1' : '')
      onLogin({ nombre: data.nombre, rol: data.rol, cambiar: !!data.debe_cambiar_clave })
    } catch (err) {
      setError(
        err.response?.status === 401
          ? 'Correo o contraseña incorrectos.'
          : err.response?.status === 403
            ? 'La cuenta no corresponde al acceso elegido. Revisa el perfil seleccionado.'
            : 'No se pudo conectar con el servidor.',
      )
    } finally {
      setCargando(false)
    }
  }

  return (
    <main className="login acceso-unificado">
      <img className="acceso-unificado-foto" src="/umbral-estudio.webp" alt="" />
      <form className="panel login-caja" onSubmit={entrar}>
        <a className="acceso-regresar" href={PORTADA}>← Volver a la portada</a>
        <div className="login-marca"><span className="acceso-arco" aria-hidden="true" /><strong>UMBRAL</strong></div>
        <h1>Gestión y familias</h1>
        <fieldset className="acceso-perfiles">
          <legend>Elige cómo quieres ingresar</legend>
          <div>{ACCESOS.map(({ id, nombre, detalle }) => (
            <label key={id} className="acceso-perfil">
              <input type="radio" name="perfil" value={id} checked={perfil === id}
                disabled={cargando} onChange={() => { setPerfil(id); setError('') }} />
              <span><strong>{nombre}</strong><small>{detalle}</small></span>
            </label>
          ))}</div>
        </fieldset>
        <label>
          <span>Correo</span>
          <input
            type="email"
            autoComplete="username"
            value={correo}
            onChange={(e) => setCorreo(e.target.value)}
            required
          />
        </label>
        <div className="acceso-contrasena">
          <label htmlFor="acceso-contrasena">Contraseña</label>
          <span className="acceso-clave">
            <input id="acceso-contrasena" type={mostrarClave ? 'text' : 'password'} autoComplete="current-password"
              value={clave} onChange={(e) => setClave(e.target.value)} required />
            <button type="button" aria-pressed={mostrarClave} onClick={() => setMostrarClave(!mostrarClave)}>
              {mostrarClave ? 'Ocultar' : 'Mostrar'}
            </button>
          </span>
        </div>
        {error && <p className="errores-simple" role="alert">{error}</p>}
        <button type="submit" disabled={cargando}>
          {cargando ? 'Ingresando...' : 'Ingresar'}
        </button>
      </form>
    </main>
  )
}
