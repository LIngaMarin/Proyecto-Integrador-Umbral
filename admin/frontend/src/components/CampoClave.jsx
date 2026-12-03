import { useState } from 'react'

// Campo de contraseña con botón de ojo para mostrarla u ocultarla.
export default function CampoClave({ autoComplete, ...resto }) {
  const [ver, setVer] = useState(false)
  return (
    <span className="campo-clave">
      <input
        type={ver ? 'text' : 'password'}
        autoComplete={autoComplete}
        required
        {...resto}
      />
      <button
        type="button"
        className="ojo"
        aria-label={ver ? 'Ocultar contraseña' : 'Mostrar contraseña'}
        aria-pressed={ver}
        onClick={() => setVer(!ver)}
      >
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z" />
          <circle cx="12" cy="12" r="3" />
          {ver && <path d="M3 3l18 18" />}
        </svg>
      </button>
    </span>
  )
}
