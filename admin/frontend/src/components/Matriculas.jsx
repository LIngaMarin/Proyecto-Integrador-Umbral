import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'
import EntregaCredencial from './EntregaCredencial'

const NUEVO_VACIO = { first_name: '', last_name: '', email: '', password: '' }
const APODERADO_VACIO = { first_name: '', last_name: '', email: '', telefono: '', password: '' }

function mensajesError(datos) {
  if (Array.isArray(datos)) return datos.flatMap(mensajesError)
  if (datos && typeof datos === 'object') return Object.values(datos).flatMap(mensajesError)
  return [String(datos)]
}

export default function Matriculas() {
  const [secciones, setSecciones] = useState([])
  const [apoderados, setApoderados] = useState([])
  const [acceso, setAcceso] = useState(null)
  const [guardando, setGuardando] = useState(false)
  const [cursos, setCursos] = useState([])
  const [alumnos, setAlumnos] = useState([])
  const [matriculas, setMatriculas] = useState([])
  const [seccionId, setSeccionId] = useState('')
  const [modo, setModo] = useState('existente')
  const [alumnoId, setAlumnoId] = useState('')
  const [nuevo, setNuevo] = useState(NUEVO_VACIO)
  const [registroApoderado, setRegistroApoderado] = useState(APODERADO_VACIO)
  const [vincularExistente, setVincularExistente] = useState(false)
  const [apoderadoId, setApoderadoId] = useState('')
  const [errores, setErrores] = useState(null)
  const [mensaje, setMensaje] = useState('')

  const cargarBase = useCallback(async () => {
    try {
      const [s, c, a, responsables] = await Promise.all([
        api.get('/secciones/'),
        api.get('/cursos/'),
        api.get('/alumnos/'),
        api.get('/matricular-nuevo/'),
      ])
      setSecciones(s.data.filter((x) => x.activa))
      setCursos(c.data)
      setAlumnos(a.data)
      setApoderados(responsables.data)
    } catch {
      setErrores({ error: 'No se pudo cargar la información del servidor' })
    }
  }, [])

  const cargarMatriculas = useCallback(async () => {
    if (!seccionId) {
      setMatriculas([])
      return
    }
    try {
      const { data } = await api.get(`/matriculas/?seccion=${seccionId}`)
      setMatriculas(data.filter((m) => m.activa))
    } catch {
      setErrores({ error: 'No se pudieron cargar las matrículas' })
    }
  }, [seccionId])

  useEffect(() => {
    cargarBase()
  }, [cargarBase])

  useEffect(() => {
    cargarMatriculas()
  }, [cargarMatriculas])

  const nombreCurso = (id) => cursos.find((c) => c.id === id)?.nombre ?? ''
  const nombreAlumno = (id) => {
    const a = alumnos.find((x) => x.id === id)
    return a ? `${a.first_name} ${a.last_name} (${a.email})` : id
  }
  const disponibles = alumnos.filter(
    (a) => !matriculas.some((m) => m.alumno === a.id),
  )

  const mostrarError = (err) => {
    const data = err.response?.data
    setErrores(
      data && typeof data === 'object'
        ? data
        : { error: 'No se pudo completar la operación.' },
    )
  }

  const matricular = async (e) => {
    e.preventDefault()
    if (guardando) return
    setGuardando(true)
    setErrores(null)
    setMensaje('')
    try {
      if (modo === 'existente') {
        await api.post('/matriculas/', {
          alumno: Number(alumnoId),
          seccion: Number(seccionId),
        })
        setMensaje('Alumno matriculado correctamente')
      } else {
        const { data } = await api.post('/matricular-nuevo/', {
          ...nuevo,
          ...(vincularExistente
            ? { apoderado: Number(apoderadoId) }
            : { nuevo_apoderado: registroApoderado }),
          seccion: Number(seccionId),
        })
        setMensaje('Alumno creado, vinculado y matriculado.')
        setAcceso({ email: data.email })
        setNuevo(NUEVO_VACIO)
        setRegistroApoderado(APODERADO_VACIO)
        setVincularExistente(false)
        setApoderadoId('')
      }
      setAlumnoId('')
      await Promise.all([cargarBase(), cargarMatriculas()])
    } catch (err) {
      mostrarError(err)
    } finally {
      setGuardando(false)
    }
  }

  const desactivar = async (matricula) => {
    setErrores(null)
    setMensaje('')
    try {
      await api.delete(`/matriculas/${matricula.id}/`)
      await Promise.all([cargarBase(), cargarMatriculas()])
    } catch (err) {
      mostrarError(err)
    }
  }

  const cambiarNuevo = (campo, e) =>
    setNuevo((prev) => ({ ...prev, [campo]: e.target.value }))

  return (
    <section className="panel">
      <h2>Matrículas</h2>
      <EntregaCredencial acceso={acceso} cerrar={() => setAcceso(null)} />

      <div className="formulario">
        <label>
          <span>Sección</span>
          <select value={seccionId} onChange={(e) => setSeccionId(e.target.value)}>
            <option value="">Selecciona...</option>
            {secciones.map((s) => (
              <option key={s.id} value={s.id}>
                {nombreCurso(s.curso)} - {s.nombre} ({s.matriculados}/{s.cupo})
              </option>
            ))}
          </select>
        </label>
      </div>

      {seccionId && (
        <>
          <div className="acciones">
            <button
              type="button"
              className={modo === 'existente' ? '' : 'secundario'}
              onClick={() => setModo('existente')}
            >
              Alumno existente
            </button>
            <button
              type="button"
              className={modo === 'nuevo' ? '' : 'secundario'}
              onClick={() => setModo('nuevo')}
            >
              Alumno nuevo
            </button>
          </div>

          <form className="formulario" onSubmit={matricular}>
            {modo === 'existente' ? (
              <label>
                <span>Alumno</span>
                <select
                  value={alumnoId}
                  onChange={(e) => setAlumnoId(e.target.value)}
                  required
                >
                  <option value="">Selecciona...</option>
                  {disponibles.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.first_name} {a.last_name} ({a.email})
                    </option>
                  ))}
                </select>
              </label>
            ) : (
              <>
                <label>
                  <span>Nombres</span>
                  <input
                    value={nuevo.first_name}
                    onChange={(e) => cambiarNuevo('first_name', e)}
                    required
                  />
                </label>
                <label>
                  <span>Apellidos</span>
                  <input
                    value={nuevo.last_name}
                    onChange={(e) => cambiarNuevo('last_name', e)}
                    required
                  />
                </label>
                <label>
                  <span>Correo</span>
                  <input
                    type="email"
                    maxLength={150}
                    value={nuevo.email}
                    onChange={(e) => cambiarNuevo('email', e)}
                    required
                  />
                </label>
                <label>
                  <span>Contraseña del alumno</span>
                  <input type="password" autoComplete="new-password" minLength={8} maxLength={128}
                    value={nuevo.password} onChange={(e) => cambiarNuevo('password', e)}
                    required aria-describedby="matricula-clave-ayuda" />
                  <small id="matricula-clave-ayuda">Mínimo 8 caracteres. Úsala para ingresar al Campus y a la app.</small>
                </label>
                <fieldset className="matricula-responsable">
                  <legend>Apoderado responsable</legend>
                  <label><span>Cuenta del apoderado</span>
                    <select value={vincularExistente ? 'existente' : 'nuevo'}
                      onChange={(e) => setVincularExistente(e.target.value === 'existente')}>
                      <option value="nuevo">Registrar al apoderado de este alumno</option>
                      <option value="existente">Vincular un apoderado ya registrado</option>
                    </select>
                  </label>
                  {vincularExistente ? <label><span>Apoderado registrado</span>
                    <select value={apoderadoId} onChange={(e) => setApoderadoId(e.target.value)} required>
                      <option value="">Elige por nombre y correo</option>
                      {apoderados.map((a) => <option key={a.id} value={a.id}>
                        {a.nombre ? a.nombre + ' · ' : ''}{a.email}
                      </option>)}
                    </select>
                  </label> : <div className="formulario">
                    {[
                      ['first_name', 'Nombres', 'text', true],
                      ['last_name', 'Apellidos', 'text', true],
                      ['email', 'Correo', 'email', true],
                      ['telefono', 'Teléfono', 'tel', false],
                      ['password', 'Contraseña del apoderado', 'password', true],
                    ].map(([campo, etiqueta, tipo, requerido]) => (
                      <label key={campo}>
                        <span>{etiqueta}</span>
                        <input type={tipo} value={registroApoderado[campo]} required={requerido}
                          autoComplete={tipo === 'password' ? 'new-password' : undefined}
                          minLength={tipo === 'password' ? 8 : undefined}
                          maxLength={{ text: 150, email: 150, tel: 20, password: 128 }[tipo]}
                          onChange={(e) => setRegistroApoderado({
                            ...registroApoderado, [campo]: e.target.value,
                          })} />
                      </label>
                    ))}
                  </div>}
                </fieldset>
              </>
            )}
            <div className="acciones">
              <button type="submit" disabled={guardando}>Matricular</button>
            </div>
          </form>
        </>
      )}

      {mensaje && <p className="ok">{mensaje}</p>}
      {errores && (
        <ul className="errores">
          {Object.entries(errores).map(([campo, msgs]) => (
            <li key={campo}>
              {campo === 'nuevo_apoderado' ? 'Apoderado' : campo}: {mensajesError(msgs).join(' ')}
            </li>
          ))}
        </ul>
      )}

      {seccionId && (
        <table>
          <thead>
            <tr>
              <th>Alumno</th>
              <th>Acciones</th>
            </tr>
          </thead>
          <tbody>
            {matriculas.length === 0 && (
              <tr>
                <td colSpan={2}>Aún no hay alumnos matriculados en esta sección.</td>
              </tr>
            )}
            {matriculas.map((m) => (
              <tr key={m.id}>
                <td>{nombreAlumno(m.alumno)}</td>
                <td className="celda-acciones">
                  <button type="button" className="peligro" onClick={() => desactivar(m)}>
                    Quitar
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  )
}
