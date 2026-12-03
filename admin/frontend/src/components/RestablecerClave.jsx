import { useEffect, useRef, useState } from 'react'
import { api } from '../api'
import EntregaCredencial from './EntregaCredencial'
import CampoClave from './CampoClave'

const roles = { ALUMNO: 'Alumnos', DOCENTE: 'Docentes', APODERADO: 'Apoderados', ADMIN: 'Administradores', COORDINADOR: 'Coordinadores' }

export default function RestablecerClave() {
  const [usuarios, setUsuarios] = useState([])
  const [rol, setRol] = useState('ALUMNO')
  const [buscar, setBuscar] = useState('')
  const [seleccion, setSeleccion] = useState(null)
  const [acceso, setAcceso] = useState(null)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const dialogo = useRef(null)

  useEffect(() => {
    api.get('/usuarios/').then((r) => setUsuarios(r.data.results || r.data))
      .catch(() => setError('No se pudo cargar la lista de usuarios.'))
  }, [])

  const visibles = usuarios.filter(u => u.rol === rol && u.activo &&
    `${u.first_name} ${u.last_name} ${u.email}`.toLocaleLowerCase().includes(buscar.trim().toLocaleLowerCase()))

  const abrir = (usuario) => {
    setSeleccion(usuario)
    setError('')
    dialogo.current.querySelector('form').reset()
    dialogo.current.showModal()
  }
  const restablecer = async (event) => {
    event.preventDefault()
    if (!seleccion || enviando) return
    const datosForm = new FormData(event.currentTarget)
    const password = datosForm.get('password')
    if (password !== datosForm.get('confirmar')) {
      setError('Las dos contraseñas no coinciden.')
      return
    }
    setError('')
    setEnviando(true)
    try {
      await api.post(`/usuarios/${seleccion.id}/restablecer-clave/`, {
        entrega: 'manual', password,
      })
      dialogo.current.close()
      setAcceso({ email: seleccion.email })
    } catch (err) {
      const datos = err.response?.data
      setError(datos?.password?.[0] || datos?.error || 'No se pudo restablecer la contraseña.')
    } finally {
      setEnviando(false)
    }
  }

  return <section className="panel">
    <h2>Contraseñas de usuarios</h2>
    <p>Ajusta el acceso y entrega la nueva contraseña directamente a la persona.</p>
    <div className="formulario">
      <label><span>Tipo de usuario</span><select value={rol} onChange={e => setRol(e.target.value)}>
        {Object.entries(roles).map(([id, nombre]) => <option key={id} value={id}>{nombre}</option>)}
      </select></label>
      <label><span>Buscar por nombre o correo</span><input type="search" value={buscar} onChange={e => setBuscar(e.target.value)} /></label>
    </div>
    {error && !seleccion && <p role="alert" className="aviso">{error}</p>}
    {visibles.length ? <div className="credenciales-tabla"><table className="tabla-claves">
      <thead><tr><th>Nombre</th><th>Correo</th><th>Acceso</th></tr></thead>
      <tbody>{visibles.map(u => <tr key={u.id}>
        <td>{`${u.first_name} ${u.last_name}`.trim() || 'Sin nombre registrado'}</td>
        <td>{u.email}</td><td><button onClick={() => abrir(u)}>Restablecer contraseña</button></td>
      </tr>)}</tbody></table></div> : <p>No hay usuarios activos para este filtro.</p>}
    <dialog className="credencial-dialogo" ref={dialogo} onClose={() => setSeleccion(null)}>
      <form className="formulario" onSubmit={restablecer}>
        <h2>Restablecer contraseña</h2><p>{seleccion?.email}</p>
        <label><span>Nueva contraseña</span><CampoClave name="password" autoComplete="new-password" minLength={8} maxLength={128} /></label>
        <label><span>Repite la nueva contraseña</span><CampoClave name="confirmar" autoComplete="new-password" minLength={8} maxLength={128} /></label>
        {error && <p role="alert" className="aviso">{error}</p>}
        <div className="acciones"><button type="submit" disabled={enviando}>Restablecer acceso</button>
          <button type="button" className="secundario" disabled={enviando} onClick={() => dialogo.current.close()}>Cancelar</button></div>
      </form>
    </dialog>
    <EntregaCredencial acceso={acceso} cerrar={() => setAcceso(null)} />
  </section>
}
