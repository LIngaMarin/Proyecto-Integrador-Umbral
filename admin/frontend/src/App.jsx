import { useEffect, useState } from 'react'
import { api } from './api'
import { aplicarMarca } from './marca'
import GestionRecurso from './components/GestionRecurso'
import Login from './components/Login'
import CambiarClave from './components/CambiarClave'
import Dashboard from './components/Dashboard'
import Horarios from './components/Horarios'
import Marca from './components/Marca'
import Rendimiento from './components/Rendimiento'
import Comparacion from './components/Comparacion'
import TemasCriticos from './components/TemasCriticos'
import Auditoria from './components/Auditoria'
import RestablecerClave from './components/RestablecerClave'
import Apoderados from './components/Apoderados'
import ConfiguracionIA from './components/ConfiguracionIA'
import CargaMasiva from './components/CargaMasiva'
import Matriculas from './components/Matriculas'
import Icono from './iconos'
import './App.css'

const ACTIVA = { nombre: 'activa', etiqueta: 'Activa', tipo: 'checkbox' }
const ACTIVO = { nombre: 'activo', etiqueta: 'Activo', tipo: 'checkbox' }
const ACADEMIA = {
  nombre: 'academia',
  etiqueta: 'Academia',
  tipo: 'select',
  requerido: true,
  relacion: { endpoint: 'academias', mostrar: 'nombre' },
}
const ROLES = [
  { valor: 'ADMIN', etiqueta: 'Administrador' },
  { valor: 'COORDINADOR', etiqueta: 'Coordinador académico' },
  { valor: 'DOCENTE', etiqueta: 'Docente' },
  { valor: 'ALUMNO', etiqueta: 'Alumno' },
  { valor: 'APODERADO', etiqueta: 'Apoderado' },
]

const SECCIONES = [
  { clave: 'panel', titulo: 'Panel', campos: [] },
  {
    clave: 'academias',
    titulo: 'Academias',
    campos: [
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      { nombre: 'logo', etiqueta: 'Logo', tipo: 'file' },
      ACTIVA,
    ],
  },
  {
    clave: 'sedes',
    titulo: 'Sedes',
    campos: [
      ACADEMIA,
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      { nombre: 'direccion', etiqueta: 'Dirección', tipo: 'text', requerido: true },
      { nombre: 'contacto', etiqueta: 'Contacto', tipo: 'text' },
      ACTIVA,
    ],
  },
  {
    clave: 'aulas',
    titulo: 'Aulas',
    campos: [
      {
        nombre: 'sede',
        etiqueta: 'Sede',
        tipo: 'select',
        requerido: true,
        relacion: { endpoint: 'sedes', mostrar: 'nombre' },
      },
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      { nombre: 'capacidad', etiqueta: 'Capacidad', tipo: 'number', requerido: true },
      ACTIVA,
    ],
  },
  {
    clave: 'ciclos',
    titulo: 'Ciclos',
    campos: [
      ACADEMIA,
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      { nombre: 'fecha_inicio', etiqueta: 'Inicio', tipo: 'date', requerido: true },
      { nombre: 'fecha_fin', etiqueta: 'Fin', tipo: 'date', requerido: true },
      ACTIVO,
    ],
  },
  {
    clave: 'festivos',
    titulo: 'Festivos',
    campos: [
      ACADEMIA,
      { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      ACTIVO,
    ],
  },
  {
    clave: 'cursos',
    titulo: 'Cursos',
    campos: [
      {
        nombre: 'ciclo',
        etiqueta: 'Ciclo',
        tipo: 'select',
        requerido: true,
        relacion: { endpoint: 'ciclos', mostrar: 'nombre' },
      },
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      ACTIVO,
    ],
  },
  {
    clave: 'secciones',
    titulo: 'Secciones',
    campos: [
      {
        nombre: 'curso',
        etiqueta: 'Curso',
        tipo: 'select',
        requerido: true,
        relacion: { endpoint: 'cursos', mostrar: 'nombre' },
      },
      { nombre: 'nombre', etiqueta: 'Sección', tipo: 'text', requerido: true },
      {
        nombre: 'aula',
        etiqueta: 'Aula',
        tipo: 'select',
        relacion: { endpoint: 'aulas', mostrar: 'nombre' },
      },
      { nombre: 'cupo', etiqueta: 'Cupo', tipo: 'number', requerido: true },
      ACTIVA,
    ],
  },
  { clave: 'matriculas', titulo: 'Matrículas', campos: [] },
  { clave: 'horarios', titulo: 'Horarios', campos: [] },
  { clave: 'marca', titulo: 'Marca', campos: [], soloAdmin: true },
  { clave: 'rendimiento', titulo: 'Rendimiento', campos: [] },
  { clave: 'comparacion', titulo: 'Comparar simulacros', campos: [] },
  { clave: 'temas', titulo: 'Temas con más errores', campos: [] },
  { clave: 'claves', titulo: 'Contraseñas', campos: [], soloAdmin: true },
  { clave: 'apoderados', titulo: 'Apoderados', campos: [], soloAdmin: true },
  { clave: 'ia', titulo: 'Inteligencia artificial', campos: [], soloAdmin: true },
  { clave: 'carga', titulo: 'Carga masiva', campos: [], soloAdmin: true },
  { clave: 'auditoria', titulo: 'Auditoría', campos: [], soloAdmin: true },
  {
    clave: 'simulacros',
    titulo: 'Simulacros',
    campos: [
      {
        nombre: 'curso',
        etiqueta: 'Curso',
        tipo: 'select',
        requerido: true,
        relacion: { endpoint: 'cursos', mostrar: 'nombre' },
      },
      { nombre: 'nombre', etiqueta: 'Nombre', tipo: 'text', requerido: true },
      { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
      ACTIVA,
    ],
  },
  {
    clave: 'resultados',
    titulo: 'Resultados',
    campos: [
      {
        nombre: 'simulacro',
        etiqueta: 'Simulacro',
        tipo: 'select',
        requerido: true,
        relacion: { endpoint: 'simulacros', mostrar: 'nombre' },
      },
      {
        nombre: 'alumno',
        etiqueta: 'Alumno',
        tipo: 'select',
        requerido: true,
        relacion: { endpoint: 'alumnos', mostrar: 'email' },
      },
      { nombre: 'puntaje', etiqueta: 'Puntaje (0 a 20)', tipo: 'number', paso: 'any', requerido: true },
    ],
  },
  {
    clave: 'usuarios',
    titulo: 'Usuarios',
    soloAdmin: true,
    campos: [
      { nombre: 'first_name', etiqueta: 'Nombres', tipo: 'text', requerido: true },
      { nombre: 'last_name', etiqueta: 'Apellidos', tipo: 'text', requerido: true },
      { nombre: 'email', etiqueta: 'Correo', tipo: 'email', requerido: true },
      {
        nombre: 'password',
        etiqueta: 'Contraseña',
        tipo: 'password',
        requeridoAlCrear: true,
        oculto: true,
      },
      { nombre: 'rol', etiqueta: 'Rol', tipo: 'select', requerido: true, opciones: ROLES },
      {
        nombre: 'sede',
        etiqueta: 'Sede (obligatoria para alumnos y docentes)',
        tipo: 'select',
        relacion: { endpoint: 'sedes', mostrar: 'nombre' },
      },
      ACTIVO,
    ],
  },
]

const GRUPOS = [
  { titulo: 'General', claves: ['panel'] },
  { titulo: 'Institución', claves: ['academias', 'sedes', 'aulas', 'ciclos', 'festivos'] },
  {
    titulo: 'Académico',
    claves: ['cursos', 'secciones', 'matriculas', 'horarios', 'simulacros', 'resultados', 'rendimiento', 'comparacion', 'temas'],
  },
  { titulo: 'Personas', claves: ['usuarios', 'apoderados', 'carga', 'claves'] },
  { titulo: 'Ajustes', claves: ['marca', 'ia', 'auditoria'] },
]

export default function App() {
  const [sesion, setSesion] = useState(() => {
    const token = localStorage.getItem('umbral_token')
    return token
      ? {
          nombre: localStorage.getItem('umbral_nombre'),
          rol: localStorage.getItem('umbral_rol'),
          cambiar: localStorage.getItem('umbral_cambiar') === '1',
        }
      : null
  })
  const [clave, setClave] = useState('panel')

  useEffect(() => {
    api
      .get('/marca/')
      .then((r) => aplicarMarca(r.data))
      .catch(() => {})
  }, [])

  if (!sesion) return <Login onLogin={setSesion} />

  const secciones = SECCIONES.filter((s) => !s.soloAdmin || sesion.rol === 'ADMIN')
  const actual = secciones.find((s) => s.clave === clave) || secciones[0]

  const salir = () => {
    localStorage.removeItem('umbral_token')
    localStorage.removeItem('umbral_nombre')
    localStorage.removeItem('umbral_rol')
    localStorage.removeItem('umbral_cambiar')
    setSesion(null)
  }

  if (sesion.cambiar) {
    return (
      <CambiarClave
        onListo={() => {
          localStorage.removeItem('umbral_cambiar')
          setSesion({ ...sesion, cambiar: false })
        }}
        onSalir={salir}
      />
    )
  }

  const iniciales = (sesion.nombre || '?')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('')

  return (
    <div className="shell">
      <aside className="lateral">
        <div className="lateral-marca">
          <svg className="marca-arco" viewBox="0 0 24 28" aria-hidden="true" focusable="false"><path d="M3.5 25V12a8.5 8.5 0 0 1 17 0v13" fill="none" stroke="#ffffff" strokeWidth="2.6" strokeLinecap="round" /><path d="M0.5 26.5h23" stroke="#ffc83d" strokeWidth="3" strokeLinecap="round" /></svg>
          <div>
            <strong>Umbral</strong>
            <span>Panel de administración</span>
          </div>
        </div>
        <nav className="menu" aria-label="Secciones del panel">
          {GRUPOS.map((g) => {
            const items = secciones.filter((s) => g.claves.includes(s.clave))
            if (items.length === 0) return null
            return (
              <div className="grupo" key={g.titulo}>
                <p className="grupo-titulo">{g.titulo}</p>
                {items.map((s) => (
                  <button
                    key={s.clave}
                    className={s.clave === actual.clave ? 'item activa' : 'item'}
                    aria-current={s.clave === actual.clave ? 'page' : undefined}
                    onClick={() => setClave(s.clave)}
                  >
                    <Icono nombre={s.clave} />
                    <span>{s.titulo}</span>
                  </button>
                ))}
              </div>
            )
          })}
        </nav>
        <nav className="menu lateral-pie" aria-label="Sesión">
          <button className="item" onClick={salir}>
            <Icono nombre="salir" />
            <span>Cerrar sesión</span>
          </button>
        </nav>
      </aside>
      <div className="principal">
        <header className="barra">
          <p className="migas">
            Umbral <span>/</span> <strong>{actual.titulo}</strong>
          </p>
          <div className="sesion">
            <span className="avatar" aria-hidden="true">
              {iniciales}
            </span>
            <span className="sesion-nombre">{sesion.nombre}</span>
          </div>
        </header>
        <main className="contenido">
          {actual.clave === 'panel' ? (
            <Dashboard />
          ) : actual.clave === 'matriculas' ? (
            <Matriculas />
          ) : actual.clave === 'horarios' ? (
            <Horarios />
          ) : actual.clave === 'marca' ? (
            <Marca />
          ) : actual.clave === 'rendimiento' ? (
            <Rendimiento />
          ) : actual.clave === 'comparacion' ? (
            <Comparacion />
          ) : actual.clave === 'temas' ? (
            <TemasCriticos />
          ) : actual.clave === 'claves' ? (
            <RestablecerClave />
          ) : actual.clave === 'apoderados' ? (
            <Apoderados />
          ) : actual.clave === 'ia' ? (
            <ConfiguracionIA />
          ) : actual.clave === 'carga' ? (
            <CargaMasiva />
          ) : actual.clave === 'auditoria' ? (
            <Auditoria />
          ) : (
            <GestionRecurso
              key={actual.clave}
              titulo={actual.titulo}
              endpoint={actual.clave}
              campos={actual.campos}
            />
          )}
        </main>
      </div>
    </div>
  )
}
