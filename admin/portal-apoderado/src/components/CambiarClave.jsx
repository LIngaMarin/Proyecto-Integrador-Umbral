import { useState } from 'react'
import { api } from '../api'
import CampoClave from './CampoClave'

export default function CambiarClave({ onListo, onSalir, voluntario = false }) {
  const [actual, setActual] = useState('')
  const [nueva, setNueva] = useState('')
  const [confirmar, setConfirmar] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)

  const guardar = async (e) => {
    e.preventDefault()
    setError('')
    if (nueva.length < 8) {
      setError('La contraseña nueva debe tener al menos 8 caracteres.')
      return
    }
    if (nueva !== confirmar) {
      setError('La confirmación no coincide con la contraseña nueva.')
      return
    }
    setGuardando(true)
    try {
      await api.post('/auth/cambiar-clave/', { clave_actual: actual, clave_nueva: nueva })
      onListo()
    } catch (err) {
      const datos = err.response?.data
      setError(
        datos?.clave_actual
          ? 'La contraseña temporal es incorrecta.'
          : datos?.clave_nueva
            ? 'La contraseña nueva no es válida.'
            : 'No se pudo cambiar la contraseña.',
      )
    } finally {
      setGuardando(false)
    }
  }

  return (
    <div className="acceso">
      <form className="tarjeta acceso-caja" onSubmit={guardar}>
        <strong className="acceso-marca">Umbral</strong>
        <h1>{voluntario ? 'Cambiar contraseña' : 'Crea tu contraseña'}</h1>
        <p>{voluntario ? 'Escribe tu contraseña actual y la nueva dos veces.' : 'Ingresaste con una contraseña temporal. Elige una nueva para continuar.'}</p>
        <label>
          <span>{voluntario ? 'Contraseña actual' : 'Contraseña temporal'}</span>
          <CampoClave value={actual} onChange={(e) => setActual(e.target.value)} autoComplete="current-password" />
        </label>
        <label>
          <span>Contraseña nueva</span>
          <CampoClave value={nueva} onChange={(e) => setNueva(e.target.value)} autoComplete="new-password" />
        </label>
        <label>
          <span>Repite la contraseña nueva</span>
          <CampoClave value={confirmar} onChange={(e) => setConfirmar(e.target.value)} autoComplete="new-password" />
        </label>
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        <button type="submit" disabled={guardando}>
          {guardando ? 'Guardando...' : 'Guardar contraseña'}
        </button>
        <button type="button" className="secundario" onClick={onSalir}>
          Salir
        </button>
      </form>
    </div>
  )
}
