import 'bootstrap/dist/css/bootstrap.min.css';
import './style.css';
import { api, session, esc, query } from './api.js';
import { validar } from './componentes.js';
import { limpiarResultados } from './practicas.js';
import { landing } from './landing.js';
import { icon, marca } from './icons.js';
import { reportes, bindReportes } from './reportes.js';
import { semana, bindHorario } from './horario.js';
import { inicioDestacado, bindInicioDestacado } from './inicio.js';
import { catalogoCursos } from './cursos.js';
import { gestion, bindGestion } from './gestion.js';

// La cuenta confirmada por el backend decide las vistas; ocultar enlaces no sustituye sus permisos.
const app = document.querySelector('#app');
let account;
let generation = 0;
let academicResults=[];
let disposeLanding=()=>{};
// La limpieza es idempotente: Bootstrap no debe disponer dos veces el mismo carrusel.
function clearLanding(){const dispose=disposeLanding;disposeLanding=()=>{};dispose();}
const roles = { DOCENTE: 'Docente', ALUMNO: 'Alumno', APODERADO: 'Apoderado', VISITANTE: 'Visitante' };
const minutosPractica = 20;
const empty = message => `<div class="empty">${esc(message)}</div>`;
const button = (label, attrs = '') => `<button class="btn btn-primary" ${attrs}>${label}</button>`;
const field = (label, name, type = 'text', attrs = '') => `<label>${label}<input class="form-control" name="${name}" type="${type}" ${attrs}></label>`;
const states = '<option value="">Todos los estados</option><option>PENDIENTE</option><option>RESPONDIDA</option><option>RESUELTA</option>';
const levels = '<option>FACIL</option><option>INTERMEDIO</option><option>DIFICIL</option>';
const badge = state => `<span class="status ${state === 'PENDIENTE' ? 'pending' : ''}">${esc(state)}</span>`;
// Las fechas sin desplazamiento proceden del calendario académico de Lima, no de la zona del navegador.
const date = value => value ? new Date(/[zZ]$|[+-]\d{2}:\d{2}$/.test(String(value)) ? value : `${value}-05:00`).toLocaleString('es-PE', { timeZone: 'America/Lima' }) : '';
const sectionOptions = () => account.secciones.map((s, i) => `<option value="${i}">${esc(s.curso)} · Sección ${esc(s.nombre)}</option>`).join('');

/** Presenta errores en una región anunciada por lectores de pantalla. */
function notice(message, success = false) {
  const acceso = document.querySelector('#login-problem');
  if (acceso && !success) {
    acceso.querySelector('p').textContent = message;
    if (!acceso.open) acceso.showModal();
    return;
  }
  const target = document.querySelector('#notice');
  if (target) target.innerHTML = `<div class="alert alert-${success ? 'success' : 'danger'}" role="${success ? 'status' : 'alert'}">${esc(message)}</div>`;
}

/** Bloquea reenvíos durante una operación y restaura controles también si falla la red. */
async function perform(element, operation) {
  const original = element.innerHTML;
  const isButton = element.tagName === 'BUTTON';
  element.disabled = true;
  element.setAttribute('aria-busy', 'true');
  if (isButton) element.textContent = 'Procesando…';
  try { await operation(); } catch (error) { notice(error.message); }
  finally {
    if (element.isConnected) {
      element.removeAttribute('aria-busy');
      // Un botón marcado como "listo" queda desactivado con su texto final.
      if (element.dataset.listo === '1') { element.disabled = true; if (isButton) element.textContent = element.dataset.textoFinal || original; }
      else { element.disabled = false; if (isButton) element.innerHTML = element.dataset.textoFinal || original; }
    }
  }
}

/** Acceso convencional: únicamente el backend valida la contraseña y devuelve la identidad autorizada. */
function login() {
  clearLanding();
  generation++;
  account = null;
  session.clear();
  limpiarResultados();
  document.title='UMBRAL · Iniciar sesión';
  app.innerHTML = `<main class="access-page"><section class="access-visual"><a href="#portada" class="wordmark">${marca()} UMBRAL</a><img src="/images/estudio.webp" alt="Apuntes de estudio para la preparación universitaria" width="1280" height="740"><div class="umbral-arco" aria-hidden="true"><div class="umbral-arco-interior"><i></i><div class="pq-pila"><div class="pq" style="--n:0"><small>Matemática</small><p>Si 2x + 6 = 14, ¿cuánto vale x?</p><ul><li><b>A</b>3</li><li class="ok"><b>B</b>4</li><li><b>C</b>5</li><li><b>D</b>8</li></ul></div><div class="pq" style="--n:1"><small>Razonamiento verbal</small><p>Antónimo de EFÍMERO</p><ul><li><b>A</b>Breve</li><li><b>B</b>Fugaz</li><li class="ok"><b>C</b>Duradero</li><li><b>D</b>Pasajero</li></ul></div><div class="pq" style="--n:2"><small>Física</small><p>¿Unidad de la fuerza en el SI?</p><ul><li><b>A</b>Joule</li><li><b>B</b>Pascal</li><li class="ok"><b>C</b>Newton</li><li><b>D</b>Watt</li></ul></div></div></div><div class="umbral-arco-linea"></div></div><div class="access-copy"><p class="eyebrow">Tu camino a la universidad</p><h2>Tu esfuerzo de hoy.<br>Tu siguiente oportunidad.</h2><p>Retoma tus prácticas y sigue avanzando hacia tu meta.</p></div></section><section class="access-form"><a class="back-link" href="#portada">← Volver al inicio</a><p class="eyebrow">Campus académico</p><h1>Qué bueno verte.</h1><p class="muted">Ingresa para continuar tu preparación.</p><div id="notice" aria-live="polite"></div><form id="login"><label for="usuario">Correo electrónico o usuario</label><input id="usuario" class="form-control" name="usuario" required maxlength="254" autocomplete="username" autocapitalize="none" spellcheck="false"><label for="password" class="mt-4">Contraseña</label><div class="password-field"><input id="password" class="form-control" name="password" type="password" required maxlength="128" autocomplete="current-password"><button id="toggle-password" type="button" aria-label="Mostrar contraseña" aria-pressed="false">Mostrar</button></div>${button('Iniciar sesión', 'id="login-submit" type="submit"')}</form><p class="muted small mt-4">Si necesitas recuperar tu acceso, comunícate con la administración de tu academia.</p><a href="#practicas">Explorar prácticas públicas ${icon('arrow')}</a></section></main>`;
  document.querySelector('.access-form').insertAdjacentHTML('beforeend',
    `<dialog id="login-problem" class="login-problem" aria-labelledby="login-problem-title">
      <h2 id="login-problem-title">No pudimos iniciar sesión</h2><p></p>
      <form method="dialog">${button('Entendido', 'autofocus')}</form></dialog>`);
  document.querySelector('#toggle-password').onclick=event=>{
    const input=document.querySelector('#password');
    const visible=input.type==='password';
    input.type=visible?'text':'password';
    event.currentTarget.textContent=visible?'Ocultar':'Mostrar';
    event.currentTarget.setAttribute('aria-label',visible?'Ocultar contraseña':'Mostrar contraseña');
    event.currentTarget.setAttribute('aria-pressed',String(visible));
  };
  document.querySelector('#login').onsubmit = event => {
    event.preventDefault();
    if(!validar(event.target))return;
    perform(event.submitter, async () => {
      const values=Object.fromEntries(new FormData(event.target));
      const access=await api('/auth/login',{method:'POST',body:values});
      session.set(access.accessToken);
      // El rol se vuelve a obtener con /cuenta; no se confía en campos manipulados del navegador.
      try { await cargarCuenta(); } catch(error){session.clear();throw error;}
      event.target.reset();
      history.replaceState(null,'','#inicio');
      await render();
    });
  };
}

/** Portada pública independiente de los paneles: no inventa actividad ni datos académicos. */
function publicHome(){
  generation++;
  clearLanding();
  account=null;
  disposeLanding=landing(app);
}

function shell(page) {
  clearLanding();
  const links = [['inicio', 'Inicio'], ...(account.rol === 'ALUMNO' ? [['cursos', 'Cursos'], ['practicas', 'Prácticas'], ['consultas', 'Mis consultas'], ['resultados', 'Resultados'], ['calendario', 'Simulacros'], ['asistencia', 'Asistencia']] : account.rol === 'DOCENTE' ? [['cursos', 'Cursos'], ['consultas', 'Consultas académicas'], ['clases', 'Clases y asistencia'], ['banco', 'Banco de preguntas'], ['resultados', 'Resultados'], ['reportes', 'Reportes académicos'], ['gestion', 'Gestión académica']] : account.rol === 'VISITANTE' ? [['practicas', 'Prácticas'], ['acceso', 'Ingresar']] : [['resultados', 'Prácticas'], ['calendario', 'Calendario'], ['seguimiento', 'Seguimiento'], ['notificaciones', 'Notificaciones']]), ...(account.rol === 'VISITANTE' ? [] : [['horario', 'Horario'], ['cuenta', 'Mi cuenta']])];
  app.innerHTML = `<div class="shell"><aside class="sidebar"><div><div class="brand">${marca()} UMBRAL</div><div class="eyebrow mt-2">Campus académico</div></div><nav aria-label="Navegación principal">${links.map(([id, label]) => `<a href="#${id}" class="${page === id ? 'active' : ''}" ${page === id ? 'aria-current="page"' : ''}>${label}</a>`).join('')}</nav><footer>Tu siguiente paso,<br>cada día más cerca.</footer></aside><div class="workspace"><header class="topbar"><div>${esc(roles[account.rol])}<br><small>${esc(account.email)}</small></div><button id="logout" class="btn btn-outline-secondary">Cerrar sesión</button></header><main><div id="notice" aria-live="polite"></div><section id="content" aria-live="polite"></section></main></div></div>`;
  document.querySelector('#logout').textContent=account.rol==='VISITANTE'?'Iniciar sesión':'Cerrar sesión';
  document.querySelector('#logout').onclick = () => { session.clear(); limpiarResultados(); history.replaceState(null,'',account.rol==='VISITANTE'?'#acceso':'#portada'); if(account.rol==='VISITANTE')login();else publicHome(); };
}

let practicaActiva = null;

/** Descarta respuestas de una navegación anterior para que no sobrescriban otra pantalla. */
async function render() {
  if (!account) return;
  const current = ++generation;
  const route = location.hash.slice(1) || 'inicio';
  const page = ({ dudas: 'consultas', sesion: 'cuenta' })[route] || route;
  if(page==='portada' || (page==='inicio' && account.rol==='VISITANTE')){publicHome();return;}
  if (page === 'acceso') { login(); return; }
  shell(page);
  const content = document.querySelector('#content');
  content.innerHTML = '<p role="status">Cargando información académica…</p>';
  try {
    const html = await ({ inicio: home, cursos, practicas, consultas, banco, resultados, calendario, asistencia, horario, cuenta, clases, notificaciones, seguimiento, reportes:()=>reportes(account), gestion:()=>gestion(account) }[page] || home)();
    if (current !== generation) return;
    content.innerHTML = html;
    // Las respuestas se consultan de nuevo al navegar para reflejar su persistencia real.
    bind(page);
    // HU41: la descarga nueva convive con los reportes anteriores y conserva su ruta PDF.
    if(page==='reportes')bindReportes(account);
    // HU 23, 24, 26, 29, 39 y 42.
    if(page==='gestion')bindGestion(account);
    content.tabIndex = -1;
    content.focus({ preventScroll: true });
    window.scrollTo({ top: 0, behavior: 'instant' });
    document.title = `UMBRAL · ${content.querySelector('h1')?.textContent || 'Campus académico'}`;
  } catch (error) { if (current === generation) { content.innerHTML = empty('No se pudo cargar esta sección.'); notice(error.message); } }
}

async function cursos() {
  if (account.rol === 'ALUMNO') {
    const lista = await api('/alumno/tandas/cursos');
    const conSecciones = lista.map(c => ({ ...c, secciones: c.secciones || account.secciones.filter(s => s.curso_id === c.id).map(s => ({ nombre: s.nombre, docentes: s.docente ? [s.docente] : [] })) }));
    return catalogoCursos(conSecciones, account.rol);
  }
  if (account.rol === 'DOCENTE') {
    const asignados = new Map();
    const nombre = [account.perfil?.nombres, account.perfil?.apellidos].filter(Boolean).join(' ') || account.email;
    for (const s of account.secciones) {
      if (!asignados.has(s.curso_id)) asignados.set(s.curso_id, { id: s.curso_id, nombre: s.curso, secciones: [] });
      asignados.get(s.curso_id).secciones.push({ nombre: s.nombre, docentes: [nombre] });
    }
    return catalogoCursos([...asignados.values()], account.rol);
  }
  return empty('Esta sección está disponible para alumnos y docentes.');
}

async function home() {
  let metrics = '';
  if (account.rol === 'ALUMNO') {
    const doubts = await api('/alumno/dudas');
    metrics = [['Consultas registradas', doubts.length], ['Pendientes', doubts.filter(d => d.estado === 'PENDIENTE').length], ['Resueltas', doubts.filter(d => d.estado === 'RESUELTA').length]].map(([label, value]) => `<article class="panel"><p class="eyebrow">${label}</p><div class="metric">${value}</div></article>`).join('');
  } else if (account.rol === 'DOCENTE') {
    const groups = await api('/docente/dudas/grupos');
    metrics = `<article class="panel"><p class="eyebrow">Temas de consulta</p><div class="metric">${groups.length}</div></article><article class="panel"><p class="eyebrow">Secciones asignadas</p><div class="metric">${account.secciones.length}</div></article>`;
  } else metrics = `<article class="panel"><p class="eyebrow">Alumnos vinculados</p><div class="metric">${account.hijos.length}</div></article>`;
  const tools=account.rol==='ALUMNO'?[['book','Prácticas','Refuerza un tema y resuelve tu siguiente pregunta.','practicas'],['chat','Mis consultas','Revisa las respuestas y continúa aprendiendo.','consultas'],['chart','Mis resultados','Revisa tus respuestas y el historial de tus prácticas.','resultados'],['calendar','Horario de clases','Consulta tus aulas y horas por día.','horario'],['calendar','Simulacros','Consulta las próximas fechas.','calendario']]:account.rol==='DOCENTE'?[['chat','Consultas académicas','Atiende los temas que necesitan tus alumnos.','consultas'],['book','Banco de preguntas','Revisa y publica material académico.','banco'],['calendar','Clases y asistencia','Organiza tus clases y registra la presencia.','clases'],['chart','Resultados y reportes','Consulta estadísticas y descarga informes.','resultados'],['chart','Reportes académicos','Consulta y exporta el rendimiento de tu sección.','reportes']]:[['calendar','Calendario','Consulta los simulacros de alumnos vinculados.','calendario'],['bell','Notificaciones','Revisa avisos académicos de asistencia.','notificaciones']];
  const saludo = account.perfil?.nombres?.trim();
  return `<p class="eyebrow">Tu espacio académico · ${esc(roles[account.rol])}</p>
    <h1>${saludo ? `Hola, ${esc(saludo)}.` : 'Bienvenido a UMBRAL.'}</h1>
    ${inicioDestacado(account.rol)}<div class="cards">${metrics}</div>
    <div class="section-intro mt-5"><h2>Tus herramientas académicas</h2></div>
    <div class="tool-grid">${tools.map(([symbol, title, texto, href]) => `<article class="tool-card">
      <span class="tool-icon" aria-hidden="true">${icon(symbol)}</span><h3>${title}</h3><p>${texto}</p>
      <a href="#${href}" aria-label="Abrir ${title}">Abrir ${icon('arrow')}</a>
    </article>`).join('')}</div>`;
}

function horarioRuta(hijoId) {
  return account.rol === 'APODERADO' ? `/apoderado/alumnos/${hijoId}/horario` : '/horario';
}

async function horario() {
  const apoderado = account.rol === 'APODERADO';
  if (apoderado && !account.hijos.length) return empty('No tienes alumnos vinculados.');
  const clases = await api(horarioRuta(account.hijos[0]?.id));
  return `<h1>Horario de clases</h1><section class="panel schedule" id="schedule">
    <header class="week-heading"><div><h2>Vista semanal</h2>
    <p>Pasa el cursor para una vista rápida. Pulsa una clase para ver el detalle.</p></div>
    ${apoderado ? `<label>Alumno<select class="form-select" id="schedule-child">
      ${account.hijos.map(h => `<option value="${h.id}">${esc(h.nombre || h.email)}</option>`).join('')}</select></label>` : ''}
    </header>
    <div id="schedule-list" aria-live="polite">${semana(clases)}</div>
    <div id="class-preview" class="week-preview" aria-hidden="true" hidden>
      <strong data-detail="curso"></strong><span data-detail="horario"></span>
      <span data-detail="docente"></span><span>Sección <b data-detail="seccion"></b></span>
    </div>
    <dialog id="class-details" class="campus-dialog class-dialog" aria-labelledby="class-title">
      <header><p class="eyebrow">Detalle de clase</p><h2 id="class-title" data-detail="curso"></h2>
        <p class="class-dialog-time"><span data-detail="dia"></span> · <span data-detail="horario"></span></p></header>
      <dl class="class-fields">
        <div><dt>Profesor</dt><dd data-detail="docente"></dd></div>
        <div><dt>Sección</dt><dd data-detail="seccion"></dd></div>
        <div><dt>Aula</dt><dd data-detail="aula"></dd></div>
        <div><dt>Sede</dt><dd data-detail="sede"></dd></div>
      </dl>
      <form method="dialog">${button('Cerrar', 'autofocus')}</form>
    </dialog></section>`;
}

async function cuenta() {
  const vista = generation;
  const datos = await api("/cuenta");
  if (vista !== generation) return "";
  account = datos;
  const perfil = account.perfil ?? {};
  const nombre = [perfil.nombres, perfil.apellidos].filter(Boolean).join(' ');
  const vinculos = account.rol === 'ALUMNO'
    ? { titulo: 'Apoderados vinculados', filas: (account.responsables ?? []).map(r =>
        [r.nombre || 'Apoderado', r.telefono || 'Teléfono sin registrar']), vacio: 'No tienes apoderados vinculados.' }
    : account.rol === 'APODERADO'
      ? { titulo: 'Alumnos vinculados', filas: account.hijos.map(h => [h.nombre || h.email, h.email]),
          vacio: 'No tienes alumnos vinculados.' }
      : { titulo: 'Cursos y secciones',
          filas: [...new Map(account.secciones.map(s => [s.id, s])).values()].map(s => [s.curso, `Sección ${s.nombre}`]),
          vacio: 'No tienes secciones asignadas.' };
  return `<h1>Mi cuenta</h1><section class="panel profile-heading"><div>
    <p class="eyebrow">${esc(roles[account.rol])}</p><h2>${esc(nombre || account.email)}</h2>
    <p class="muted mb-0">${esc(account.email)}</p></div></section>
    <div class="profile-grid"><section class="panel profile-interests">
      <header class="profile-contact-heading">
        <div><span class="profile-interests-icon" aria-hidden="true">${icon('book')}</span>
          <h2>Contacto e intereses</h2></div>
        <button type="button" class="btn btn-outline-secondary" id="edit-contact">Actualizar datos</button>
      </header>
      <dl class="profile-contact-data">
        <div><dt>Teléfono</dt><dd id="profile-phone-saved">${esc(perfil.telefono || 'Sin registrar')}</dd></div>
        <div><dt>Mis intereses</dt><dd id="profile-interests-saved" class="preserve">${esc(perfil.intereses || 'Sin registrar')}</dd></div>
      </dl>
      <dialog id="profile-edit" class="campus-dialog" aria-labelledby="profile-edit-title">
        <h2 id="profile-edit-title">Actualizar datos</h2>
        <form id="save-contact" class="contact-form">
          ${field('Teléfono', 'telefono', 'tel', `maxlength="30" autocomplete="tel" value="${esc(perfil.telefono || '')}"`)}
          <div class="contact-field"><label for="profile-interests-input">Intereses</label>
            <textarea id="profile-interests-input" class="form-control" name="intereses" maxlength="250" rows="3">${esc(perfil.intereses || '')}</textarea></div>
          <p class="contact-error" role="alert"></p>
          <div class="actions">${button('Guardar cambios', 'type="submit"')}
            <button id="cancel-contact" class="btn btn-outline-secondary" type="button">Cancelar</button></div>
        </form>
      </dialog>
      <p id="profile-saved-status" class="profile-saved-status" role="status"></p>
    </section><section class="panel"><h2>${vinculos.titulo}</h2>
    ${vinculos.filas.map(([primario, secundario]) => `<div class="profile-row"><strong>${esc(primario)}</strong>
      <span>${esc(secundario)}</span></div>`).join('') || empty(vinculos.vacio)}
    </section></div>
    <section class="panel" aria-labelledby="clave-titulo"><h2 id="clave-titulo">Cambiar contraseña</h2>
      <p class="muted">Escribe tu contraseña actual y la nueva dos veces. Debe tener al menos 8 caracteres.</p>
      <form id="change-password" class="password-form" novalidate>
        ${campoClave('Contraseña actual', 'actual', 'current-password')}
        ${campoClave('Contraseña nueva', 'nueva', 'new-password')}
        ${campoClave('Repite la contraseña nueva', 'confirmar', 'new-password')}
        <p class="contact-error" id="password-error" role="alert"></p>
        <div class="actions">${button('Cambiar contraseña', 'type="submit"')}</div>
        <p class="muted" id="password-ok" role="status"></p>
      </form></section>`;
}

/** Campo de contraseña con botón de ojo para mostrarla u ocultarla. */
const campoClave = (etiqueta, nombre, auto) => `<label class="password-field"><span>${etiqueta}</span>
  <span class="password-input"><input class="form-control" type="password" name="${nombre}" autocomplete="${auto}" maxlength="128" required>
  <button type="button" class="eye-toggle" aria-label="Mostrar contraseña" aria-pressed="false" data-eye>
    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg></button></span></label>`;

async function practicas() {
  if (!['ALUMNO', 'VISITANTE'].includes(account.rol)) return empty('Esta sección está disponible para alumnos.');
  if (account.rol === 'ALUMNO') {
    const vista = generation;
    const { practica } = await api('/alumno/tandas/actual');
    if (vista !== generation) return '';
    practicaActiva = practica;
    if (practica) return `<h1>Prácticas</h1><div id="questions"><section class="panel">
      <h2>Práctica pendiente</h2><p>${esc(practica.curso)} · ${esc(nivelPractica(practica.dificultad))} · ${practica.respondidas} de 10 respondidas</p>
      <div class="actions">${button('Continuar práctica', 'id="resume-practice"')}
      <button class="btn btn-outline-secondary" id="close-practice">Cerrar esta práctica</button></div></section></div>`;
    const cursos = await api('/alumno/tandas/cursos');
    return `<h1>Prácticas</h1><p class="muted">Cada práctica reúne diez preguntas. Elige un curso de tu matrícula y un nivel para empezar.</p>${cursos.length ? `<form id="start-practice" class="panel filters">
      <label>Curso<select class="form-select" name="cursoId" required><option value="">Elige tu curso</option>
      ${cursos.map(c => `<option value="${c.id}">${esc(c.nombre)}</option>`).join('')}</select></label>
      <label>Nivel<select class="form-select" name="dificultad">${levels}</select></label>
      ${button('Iniciar práctica', 'type="submit"')}</form>` : empty('No tienes cursos con matrícula activa.')}
      <div id="questions"></div>`;
  }
  return `<p class="eyebrow">Aprende a tu ritmo</p><h1>Prácticas</h1><p class="muted">Elige un tema y pon a prueba lo que aprendiste.</p><form id="practice-search" class="panel filters">${field('Tema', 'tema', 'text', 'required maxlength="255" placeholder="Nombre del tema"')}<label>Dificultad<select class="form-select" name="dificultad">${levels}</select></label>${button('Buscar preguntas')}</form><div id="questions">${empty('Selecciona un tema para comenzar.')}</div>`;
}

const estadoConsulta = d => d.estado === 'PENDIENTE' && d.respuestaId ? 'RESPONDIDA' : d.estado;

function doubtRow(d, teacher = false) {
  return `<article class="question doubt-entry"><div class="d-flex justify-content-between gap-3">${badge(estadoConsulta(d))}<small class="muted">${esc(date(d.fecha))}</small></div>${d.tema ? `<h3 class="mt-3">${esc(d.tema)}</h3>` : ''}<p class="preserve mt-3">${esc(d.texto)}</p><div class="actions">${d.respuestaId && !teacher ? button('Ver respuesta', `data-answer="${d.id}"`) : ''}${d.respuestaId && d.estado !== 'RESUELTA' ? button('Marcar como resuelta', `data-resolve="${d.id}"`) : ''}<button class="btn btn-outline-secondary" data-history="${d.id}">Ver historial</button></div><div id="detail-${d.id}" class="mt-3 preserve"></div></article>`;
}

async function consultas() {
  if (account.rol === 'ALUMNO') {
    const doubts = await api('/alumno/dudas');
    const cursos = [...new Map(account.secciones.map(s => [s.curso_id, s.curso])).entries()];
    const disponibles = account.secciones.some(s => s.docente_id && s.docente);
    return `<h1>Mis consultas académicas</h1>
      <article class="panel"><h2>Nueva consulta</h2>${disponibles ? `<form id="new-doubt">
      <div class="filters"><label>Curso<select class="form-select" name="curso" required><option value="">Selecciona tu curso</option>
      ${cursos.map(([id, nombre]) => `<option value="${id}">${esc(nombre)}</option>`).join('')}</select></label>
      <label>Docente y sección<select class="form-select" name="seccion" required disabled><option value="">Elige el curso primero</option></select></label>
      <label>Tema<select class="form-select" name="tema" required disabled><option value="">Elige el curso primero</option></select></label></div>
      <label class="w-100 mt-3">Tu consulta<textarea class="form-control" name="texto" required maxlength="4000" rows="3"></textarea></label>
      ${button('Enviar consulta', 'type="submit" disabled')}</form>` : empty('Necesitas un curso matriculado con un docente asignado.')}</article>
      <article class="panel"><div class="filters"><h2>Historial de consultas</h2><label>Estado<select id="doubt-state" class="form-select">${states}</select></label></div>
      <div id="doubts">${doubts.map(d => doubtRow(d)).join('') || empty('Todavía no has registrado consultas.')}</div></article>`;

  }
  if (account.rol !== 'DOCENTE') return empty('Esta sección está disponible para alumnos y docentes.');
  const groups = await api('/docente/dudas/grupos');
  // Los recuentos se calculan con las dudas reales de cada grupo autorizado.
  const details = await Promise.all(groups.map(async g => ({ ...g, dudas: await api(`/docente/dudas/grupos/${g.id}`) })));
  window.umbralGroups = details;
  return `<p class="eyebrow">Acompañamiento académico</p><h1>Centro de consultas académicas</h1><p class="muted">Abre un tema y envía una respuesta al grupo. Después puedes abrir «Ver preguntas relacionadas» y marcar cada consulta como resuelta. El alumno también puede cerrarla cuando revise la respuesta.</p><div class="panel filters">${field('Buscar tema', 'tema', 'search', 'id="group-search"')}<label>Estado<select id="group-state" class="form-select">${states}</select></label></div><div id="groups">${groupsHtml(details)}</div>`;
}

function groupsHtml(groups, term = '', state = '') {
  const visible = groups.filter(g => g.tema.toLocaleLowerCase().includes(term.toLocaleLowerCase()) && (!state || g.dudas.some(d => estadoConsulta(d) === state)));
  return visible.map(g => `<article class="panel" data-grupo="${g.id}"><div class="d-flex justify-content-between"><h2>${esc(g.tema)}</h2><span class="status">${g.dudas.length} consultas</span></div><p class="muted">${esc(account.secciones.find(s => s.id === g.seccionId)?.nombre || 'Sección asignada')} · ${g.dudas.filter(d => estadoConsulta(d) === 'PENDIENTE').length} pendientes</p><details><summary>Ver preguntas relacionadas</summary>${g.dudas.filter(d => !state || estadoConsulta(d) === state).map(d => doubtRow(d, true)).join('')}<button class="btn btn-outline-secondary mt-2" data-group-history="${g.id}">Ver respuestas del grupo</button><div id="group-history-${g.id}" class="preserve mt-3"></div></details>${g.dudas.some(d => d.estado === 'PENDIENTE' && !d.respuestaId) ? `<form data-group-response="${g.id}" class="mt-4"><label class="w-100">Respuesta para las consultas sin atender<textarea class="form-control" name="texto" required maxlength="10000" rows="3"></textarea></label>${button('Enviar respuesta al grupo')}</form>` : '<p class="muted mt-3">Las consultas de este grupo ya fueron atendidas.</p>'}</article>`).join('') || empty('No hay consultas para estos filtros.');
}

async function banco() {
  if (account.rol !== 'DOCENTE') return empty('Esta sección está disponible para docentes.');
  const questions = await api(`/docente/preguntas?${query({ docenteId: account.id })}`);
  return `<p class="eyebrow">Material académico</p><h1>Banco de preguntas</h1><p class="muted">Revisa las preguntas y publica el material aprobado para tus alumnos.</p><article class="panel"><h2>Importar boletín</h2><p class="muted">Selecciona un PDF con preguntas, opciones y respuestas para revisarlas antes de publicarlas.</p><form id="upload-bulletin" class="filters"><label>Boletín PDF (hasta 1 MB)<input class="form-control" type="file" name="file" accept="application/pdf,.pdf" required></label>${button('Importar preguntas')}</form><details class="mt-3"><summary>Formato del boletín</summary><p>Usa un bloque por pregunta, con texto seleccionable y estos campos:</p><pre>Tema: Algebra
Dificultad: FACIL
Pregunta: Resuelve 2x + 6 = 14
A) 2
B) 4
C) 6
D) 8
Correcta: B</pre><p>Los niveles admitidos son FACIL, INTERMEDIO y DIFICIL. Las imágenes escaneadas necesitan convertirse en texto antes de importar.</p></details></article><form id="bank-search" class="filters panel">${field('Tema', 'tema')}<label>Dificultad<select class="form-select" name="dificultad"><option value="">Todas</option>${levels}</select></label>${button('Filtrar')}</form><div id="bank-list">${bankHtml(questions)}</div>`;
}

const event_submitter = f => f.querySelector('.actions button:not([type="button"])');

function bankHtml(questions) {
  return questions.map(p => `<article class="panel" data-pregunta="${p.id}"><div class="d-flex justify-content-between"><h2>${esc(p.tema)}</h2>${badge(p.estado)}</div><form data-question="${p.id}"><label class="w-100">Enunciado<textarea class="form-control" name="enunciado" required>${esc(p.enunciado)}</textarea></label><div class="filters mt-2">${field('Tema', 'tema', 'text', `required value="${esc(p.tema)}"`)}<label>Dificultad<select class="form-select" name="dificultad">${['FACIL', 'INTERMEDIO', 'DIFICIL'].map(l => `<option ${l === p.dificultad ? 'selected' : ''}>${l}</option>`).join('')}</select></label></div><label class="w-100 mt-3">Opciones (una por línea)<textarea class="form-control" name="opciones" required>${esc(p.opciones.join('\n'))}</textarea></label>${field('Respuesta correcta', 'respuestaCorrecta', 'text', `required value="${esc(p.respuestaCorrecta)}"`)}<div class="actions">${button(p.estado === 'APROBADA' ? 'Guardar cambios' : 'Guardar y aprobar')}<button type="button" class="btn btn-outline-secondary" data-solution="${p.id}">Generar solucionario</button><button type="button" class="btn btn-outline-secondary" data-review-solution="${p.id}">Revisar solucionario</button><button type="button" class="btn btn-outline-secondary" data-variant="${p.id}">Crear variante de ecuación</button></div></form><form data-reject="${p.id}" class="filters mt-3">${field('Motivo de rechazo', 'motivoRechazo', 'text', 'required maxlength="255"')}<button class="btn btn-outline-danger">Rechazar</button></form><div id="solution-${p.id}" class="preserve mt-3"></div><p class="muted mt-2" id="aviso-${p.id}" role="status" aria-live="polite"></p></article>`).join('') || empty('No se encontraron preguntas.');
}

async function resultados() {
  if (account.rol === 'ALUMNO') {
    const attempts=await api('/practicas/respuestas');
    academicResults=attempts;
    const correctas = attempts.filter(a => a.correcta).length;
    return `<h1>Mis resultados</h1><section class="panel"><h2>Resumen de prácticas</h2>
      <dl class="activity-metrics"><div><dt>Respondidas</dt><dd class="metric">${attempts.length}</dd></div>
      <div><dt>Correctas</dt><dd class="metric">${correctas}</dd></div>
      <div><dt>Por reforzar</dt><dd class="metric">${attempts.length - correctas}</dd></div></dl></section>
      <section class="panel"><h2>Historial de prácticas</h2><div class="filters">
        <label>Curso o tema<select id="result-topic" class="form-select"><option value="">Todos</option>
        ${[...new Set(attempts.map(a => a.tema))].sort().map(t => `<option>${esc(t)}</option>`).join('')}</select></label>
        <label>Resultado<select id="result-state" class="form-select"><option value="">Todos</option>
        <option value="correcta">Correctas</option><option value="incorrecta">Por reforzar</option></select></label></div>
        <div id="result-list" class="history-list mt-3" aria-live="polite">${resultsHtml(attempts)}</div></section>`;

  }
  if (account.rol === 'APODERADO') {
    const alumnos = await Promise.all(account.hijos.map(async h => ({
      ...h, ...(await api(`/apoderado/alumnos/${h.id}/practicas`)),
    })));
    return `<h1>Prácticas de mis alumnos</h1>
      ${alumnos.map(a => `<article class="panel"><h2>${esc(a.email)}</h2>
        <dl class="activity-metrics"><div><dt>Respuestas enviadas</dt><dd class="metric">${a.intentos}</dd></div>
        <div><dt>Aciertos</dt><dd class="metric">${a.aciertos}</dd></div></dl></article>`).join('') || empty('No tienes alumnos vinculados.')}`;
  }
  if (account.rol !== 'DOCENTE') return empty('Esta sección está disponible para docentes.');
  const [summary, alumnos] = await cargarActividad();
  return `<p class="eyebrow">Seguimiento del aprendizaje</p><h1>Resultados y reportes</h1><article class="panel"><h2>Resumen semanal</h2><form id="weekly" class="filters">${field('Fecha de la semana', 'semana', 'date', `required value="${summary.inicio}" max="${fechaLima.format(new Date())}"`)}${button('Consultar')}</form><div id="weekly-result" class="mt-3">${summaryHtml(summary, alumnos)}</div></article><article class="panel"><h2>Rendimiento por sección</h2>${account.secciones.length ? `<form id="section-results" class="filters"><label>Sección<select class="form-select" name="seccion">${sectionOptions()}</select></label>${button('Consultar temas por reforzar')}<button type="button" class="btn btn-outline-secondary" id="download-pdf">Descargar informe PDF</button></form><div id="weak-topics" class="mt-3"></div>` : empty('No tienes secciones asignadas.')}</article>`;
}

function cargarActividad(semana) {
  const filtro = semana ? `?${query({ semana })}` : '';
  return Promise.all([
    api(`/docente/resumen-semanal${filtro}`),
    api(`/docente/actividad-practicas${filtro}`),
  ]);
}

function lunesDeSemana(fecha) {
  const dia = new Date(`${fecha}T00:00:00Z`);
  dia.setUTCDate(dia.getUTCDate() - (dia.getUTCDay() + 6) % 7);
  return dia.toISOString().slice(0, 10);
}

function summaryHtml(s, alumnos) {
  const metricas = [
    ['Respuestas enviadas', s.intentosPractica],
    ['Aciertos', s.aciertosPractica],
    ['Alumnos que practicaron', s.alumnosPractica],
  ];
  const operacion = [
    ['Preguntas creadas', s.preguntasCreadas],
    ['Preguntas aprobadas', s.preguntasCreadasActualmenteAprobadas],
    ['Consultas recibidas', s.dudasRegistradas],
    ['Respuestas grupales', s.respuestasAgrupadas],
    ['Consultas resueltas', s.dudasResueltas],
  ];
  const inicio = new Date(`${s.inicio}T00:00:00Z`);
  const fin = new Date(`${s.finExclusivo}T00:00:00Z`);
  fin.setUTCDate(fin.getUTCDate() - 1);
  const formato = new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeZone: 'UTC' });
  return `<p class="muted">${esc(formato.formatRange(inicio, fin))}${fechaLima.format(new Date()) < s.finExclusivo ? ' · Semana en curso' : ''}</p>
    <dl class="activity-metrics">${metricas.map(([nombre, cantidad]) => `<div><dt>${nombre}</dt><dd class="metric">${cantidad}</dd></div>`).join('')}</dl>
    <h3>Actividad por alumno</h3>
    ${alumnos.length ? `<div class="table-wrap"><table class="table"><thead><tr><th scope="col">Alumno</th><th scope="col">Respuestas</th><th scope="col">Aciertos</th></tr></thead><tbody>
      ${alumnos.map(a => `<tr><th scope="row">${esc(a.nombre)}</th><td>${a.intentos}</td><td>${a.aciertos}</td></tr>`).join('')}</tbody></table></div>` : empty('Tus alumnos aún no registran respuestas en esta semana.')}
    <details><summary>Preguntas y consultas de la semana</summary><dl class="activity-details">${operacion.map(([nombre, cantidad]) => `<div><dt>${nombre}</dt><dd>${cantidad}</dd></div>`).join('')}</dl></details>`;
}

/** El historial muestra la evaluación guardada por el servidor, nunca calcula una nota local. */
function resultsHtml(rows) {
  return rows.map(r => `<details class="attempt-card ${r.correcta ? 'attempt-correct' : 'attempt-review'}">
    <summary><span class="status ${r.correcta ? 'revision-correcta' : 'revision-incorrecta'}">${r.correcta ? 'Correcta' : 'Por reforzar'}</span>
    <strong>${esc(r.tema)}</strong><small class="muted">${esc(date(r.fecha))}</small></summary>
    <div class="attempt-detail"><p class="preserve">${esc(r.enunciado)}</p><p><strong>Tu respuesta</strong> · ${esc(r.respuesta)}</p>
    <button type="button" class="btn btn-outline-secondary" data-history-solution="${r.preguntaId}">Ver solucionario</button>
    <p class="preserve mt-2" aria-live="polite"></p></div></details>`).join('')
    || empty('Todavía no tienes intentos registrados para este filtro.');
}

const fechaLima = new Intl.DateTimeFormat('sv-SE', { timeZone: 'America/Lima' });
const fechaSimulacro = new Intl.DateTimeFormat('es-PE', {
  dateStyle: 'full', timeZone: 'UTC',
});

function eventosHtml(eventos) {
  const fechas = new Map();
  for (const evento of eventos) {
    if (!fechas.has(evento.fecha)) fechas.set(evento.fecha, []);
    fechas.get(evento.fecha).push(evento);
  }
  return [...fechas].map(([fecha, items]) => `<article class="simulation-card">
    <div class="simulation-date"><time datetime="${esc(fecha)}">${esc(fechaSimulacro.format(new Date(fecha)))}</time></div>
    <div><p class="eyebrow">${fecha >= fechaLima.format(new Date()) ? 'Próxima fecha' : 'Fecha pasada'}</p>
    <h2>Simulacros de tus cursos</h2><ul>${items.map(e => `<li>${esc(e.nombre)}</li>`).join('')}</ul></div>
    </article>`).join('') || empty('Aún no hay simulacros programados para tus cursos en estas fechas.');
}

function rutaCalendario(alumnoId, desde, hasta) {
  const ruta = account.rol === 'ALUMNO' ? '/alumno/simulacros' : `/apoderado/alumnos/${alumnoId}/simulacros`;
  return `${ruta}?${query({ desde, hasta })}`;
}

async function asistencia() {
  if (account.rol !== 'ALUMNO') return empty('Esta sección está disponible para alumnos.');
  const registros = await api('/alumno/asistencia');
  const filas = registros.map(r => `<tr><td>${esc(fechaSimulacro.format(new Date(r.fecha)))}</td><td>${badge(r.estado)}</td></tr>`).join('');
  return `<h1>Mi asistencia</h1><p class="muted">Registro diario de los últimos 30 días.</p>
    ${filas ? `<div class="panel table-wrap"><table class="table"><thead><tr><th scope="col">Fecha</th><th scope="col">Estado</th></tr></thead><tbody>${filas}</tbody></table></div>`
             : empty('Aún no tienes asistencia diaria registrada.')}`;
}

async function calendario() {
  const esAlumno = account.rol === 'ALUMNO';
  if (!esAlumno && account.rol !== 'APODERADO') return empty('Esta sección está disponible para alumnos y apoderados.');
  if (!esAlumno && !account.hijos.length) return empty('No tienes alumnos vinculados.');
  const ahora = new Date();
  const desde = fechaLima.format(ahora);
  const hasta = fechaLima.format(new Date(ahora.getTime() + 30 * 86400000));
  const hijos = esAlumno ? [] : account.hijos;
  const eventos = await api(rutaCalendario(hijos[0]?.id, desde, hasta));
  return `<h1>Simulacros</h1><form id="calendar-search" class="panel filters">
    ${esAlumno ? '' : `<label>Alumno<select class="form-select" name="alumno">${hijos.map(h => `<option value="${h.id}">${esc(h.email)}</option>`).join('')}</select></label>`}
    ${field('Desde', 'desde', 'date', `required value="${desde}"`)}
    ${field('Hasta', 'hasta', 'date', `required value="${hasta}"`)}
    ${button('Consultar calendario')}</form><div id="calendar-list" aria-live="polite">${eventosHtml(eventos)}</div>`;
}

function enunciadoHtml(texto, tema) {
  const bloques = texto.split(/\n\s*\n/);
  if (tema === 'Comunicación' && bloques.length > 1) {
    const [habilidad, ...contenido] = bloques;
    const pregunta = contenido.pop();
    return `<p class="eyebrow">${esc(habilidad)}</p>
      ${contenido.length ? `<blockquote class="practice-reading preserve">${esc(contenido.join('\n\n'))}</blockquote>` : ''}
      <h2 class="practice-prompt preserve">${esc(pregunta)}</h2>`;
  }
  return `<h2 class="practice-prompt preserve">${esc(texto)}</h2>`;
}

/** Muestra solo la pregunta vigente; el servidor conserva el orden y confirma cada avance. */
const nivelPractica = valor => ({ FACIL: 'Fácil', INTERMEDIO: 'Intermedio', DIFICIL: 'Difícil' })[valor] ?? valor;

function mostrarPractica(panel, estado) {
  const p = estado.pregunta;
  if (!p) {
    panel.innerHTML = `<section class="panel"><h2>Resultados de la práctica</h2>
      <p>${esc(estado.curso)} · ${esc(estado.dificultad)}</p>
      <p><strong>${estado.correctas} de 10 correctas</strong> · ${10 - estado.correctas} por revisar</p>
      ${button('Iniciar otra práctica', 'type="button" id="new-practice"')}</section>`
      + (estado.revision ?? estado.errores).map(e => `<article class="panel revision ${e.correcta ? 'revision-correcta' : 'revision-incorrecta'}">
        <p class="revision-estado">${e.correcta ? '✓ Correcta' : '✕ Incorrecta'}</p>
        <h3 class="preserve">${esc(e.enunciado)}</h3>
        <p>Tu respuesta: ${esc(e.respuesta)}</p>
        <div class="d-flex flex-wrap gap-2">
          <button type="button" class="btn btn-outline-secondary" data-solucion="${e.preguntaId}">Ver solucionario</button>
          <button type="button" class="btn btn-outline-secondary" data-ia="${e.preguntaId}">✨ Explícame con IA</button></div>
        <div class="solucion-caja" data-caja="solucion" hidden></div>
        <div class="solucion-caja solucion-ia" data-caja="ia" hidden></div></article>`).join('');
    panel.querySelector('#new-practice').onclick = () => render();
    const mostrar = (caja, texto, titulo) => { caja.hidden = false; caja.innerHTML = `<strong>${titulo}</strong><p class="preserve">${esc(texto)}</p>`; };
    panel.querySelectorAll('[data-solucion]').forEach(b => {
      b.onclick = () => perform(b, async () => {
        const caja = b.closest('article').querySelector('[data-caja="solucion"]');
        try {
          const s = await api(`/practicas/preguntas/${b.dataset.solucion}/solucionario`);
          mostrar(caja, [`Respuesta: ${s.respuestaCorrecta}`, s.pasoAPaso, s.explicacionErroresComunes].filter(Boolean).join('\n'), 'Solucionario');
        } catch (error) {
          mostrar(caja, error.status === 404 ? 'El docente todavía no ha publicado un solucionario.' : error.message, 'Solucionario');
        }
      });
    });
    panel.querySelectorAll('[data-ia]').forEach(b => {
      b.onclick = () => perform(b, async () => {
        const caja = b.closest('article').querySelector('[data-caja="ia"]');
        try {
          const x = await api(`/practicas/preguntas/${b.dataset.ia}/explicacion`, { method: 'POST' });
          mostrar(caja, x.explicacion, x.generadaPorIA ? '✨ Explicación con IA' : 'Explicación');
        } catch (error) {
          mostrar(caja, error.message, '✨ Explicación con IA');
        }
      });
    });
    return;
  }

  panel.innerHTML = `<section class="exam">
    <header class="exam-header">
      <div><p class="eyebrow">Práctica de admisión · ${esc(nivelPractica(estado.dificultad))}</p>
        <h2>${esc(estado.curso)}</h2></div>
      <div class="exam-clock"><span>${icon('calendar')} Tiempo sugerido</span>
        <output role="timer" aria-label="Tiempo de la práctica" aria-live="off"></output>
        <button type="button" class="btn btn-outline-light btn-sm" id="pausar-practica">Pausar práctica</button></div>
      </header>
    <div class="exam-progress">
      <p><strong>Pregunta ${estado.respondidas + 1} de 10</strong> <span>${estado.respondidas} respondidas</span></p>
      <ol aria-label="Progreso de la práctica">${Array.from({ length: 10 }, (_, i) =>
        `<li class="${i < estado.respondidas ? 'done' : ''}" ${i === estado.respondidas ? 'aria-current="step"' : ''}>${i + 1}</li>`).join('')}</ol>
    </div>
    <article class="exam-paper">
      ${enunciadoHtml(p.enunciado, p.tema)}
      <form><fieldset><legend class="fs-6">Marca una alternativa</legend>
      ${p.opciones.map((o, i) => `<label class="practice-option"><input type="radio" name="respuesta" value="${esc(o)}" required><strong>${String.fromCharCode(65 + i)}.</strong><span class="preserve">${esc(o)}</span></label>`).join('')}
      </fieldset><div class="actions">${button(estado.respondidas === 9 ? 'Terminar práctica' : 'Guardar y avanzar', 'type="submit"')}</div>
      </form>
    </article></section>`;
  const form = panel.querySelector('form');
  const reloj = iniciarCronometro(panel.querySelector('[role="timer"]'), estado.id);
  const botonPausa = panel.querySelector('#pausar-practica');
  const hoja = panel.querySelector('.exam-paper');
  botonPausa.onclick = () => {
    const pausada = botonPausa.dataset.pausada !== '1';
    botonPausa.dataset.pausada = pausada ? '1' : '0';
    botonPausa.textContent = pausada ? 'Reanudar práctica' : 'Pausar práctica';
    hoja.hidden = pausada;
    panel.querySelector('.exam-progress').hidden = pausada;
    reloj.pausar(pausada);
  };
  form.onsubmit = event => {
    event.preventDefault();
    const enviar = form.querySelector('button[type="submit"]');
    if (enviar.disabled || !validar(form)) return;
    const respuesta = new FormData(form).get('respuesta');
    return perform(enviar, async () => {
      const siguiente = await api(`/alumno/tandas/${estado.id}/respuestas`, { method: 'POST', body: { preguntaId: p.id, respuesta } });
      if (practicaActiva?.id !== estado.id) return;
      practicaActiva = siguiente.pregunta ? siguiente : null;
      const destino = document.querySelector('#questions');
      if (destino === panel && panel.isConnected) mostrarPractica(panel, siguiente);
    });
  };
}

function iniciarCronometro(reloj, practicaId) {
  const limite = minutosPractica * 60;
  // Se guarda el tiempo que queda: al pausar o recargar, el reloj sigue desde ahí.
  const clave = `umbral-reloj-${practicaId}`;
  let restanteMs = limite * 1000;
  try {
    const guardado = localStorage.getItem(clave);
    if (guardado !== null) restanteMs = Math.max(0, Number(guardado) || 0);
  } catch { /* sin almacenamiento: el reloj cuenta desde el inicio */ }
  let ultimo = performance.now();
  let enPausa = false;
  const actualizar = () => {
    const ahora = performance.now();
    if (!enPausa) restanteMs = Math.max(0, restanteMs - (ahora - ultimo));
    ultimo = ahora;
    try { localStorage.setItem(clave, String(Math.round(restanteMs))); } catch { /* sin almacenamiento */ }
    const segundos = Math.ceil(restanteMs / 1000);
    const minutos = Math.floor(segundos / 60);
    const resto = segundos % 60;
    reloj.textContent = `${String(minutos).padStart(2, '0')}:${String(resto).padStart(2, '0')}`;
    reloj.classList.toggle('over-time', segundos === 0);
    return segundos;
  };
  const control = { pausar: valor => { actualizar(); enPausa = valor; ultimo = performance.now(); reloj.classList.toggle('paused', valor); } };
  if (actualizar() === 0) return control;
  const intervalo = setInterval(() => {
    if (!reloj.isConnected || actualizar() === 0) clearInterval(intervalo);
  }, 250);
  return control;
}

/** La lista de asistencia sale de las matrículas reales; no se escriben alumnos manualmente. */
async function clases() {
  if (account.rol !== 'DOCENTE') return empty('Esta sección está disponible para docentes.');
  const lista = await api('/docente/clases');
  const abiertas = lista.filter(c => !c.cerrada).sort((a, b) => a.fin.localeCompare(b.fin));
  const cerradas = lista.filter(c => c.cerrada).sort((a, b) => b.fin.localeCompare(a.fin));
  return `<h1>Clases y asistencia</h1><div class="class-layout">
    <section class="panel"><h2>Programar clase</h2>${account.secciones.length ? `<form id="new-class" class="class-form">
      ${field('Nombre de la clase', 'titulo', 'text', 'required maxlength="150"')}
      <label>Sección<select class="form-select" name="seccion">${sectionOptions()}</select></label>
      ${field('Finalización (hora de Lima)', 'fin', 'datetime-local', 'required')}
      ${button('Programar clase', 'type="submit"')}</form>` : empty('No tienes secciones asignadas.')}</section>
    <section><h2>Clases abiertas <span class="status" id="n-abiertas">${abiertas.length}</span></h2>
      <p class="muted" id="aviso-clases" role="status" aria-live="polite"></p>
      <div id="clases-abiertas">${abiertas.map(claseHtml).join('') || empty('No hay clases abiertas.')}</div>
      <details class="mt-4"><summary>Clases cerradas (<span id="n-cerradas">${cerradas.length}</span>)</summary>
        <div class="mt-3" id="clases-cerradas">${cerradas.map(claseHtml).join('') || empty('Todavía no hay clases cerradas.')}</div></details>
    </section></div>`;
}

function claseHtml(c) {
  const seccion = account.secciones.find(s => s.id === c.seccion_id)?.nombre;
  return `<article class="panel"><div class="d-flex justify-content-between align-items-start gap-2">
    <h3>${esc(c.titulo)}</h3>${badge(c.cerrada ? 'CERRADA' : 'ABIERTA')}</div>
    <p class="muted">${esc(date(c.fin))}${seccion ? ` · Sección ${esc(seccion)}` : ''}</p>
    <div class="actions"><button class="btn btn-outline-secondary" data-class-students="${c.id}" data-class-closed="${c.cerrada}">Ver asistencia</button>
      ${!c.cerrada ? button('Cerrar asistencia', `data-close-class="${c.id}"`) : ''}</div><div id="class-${c.id}" class="mt-3"></div></article>`;
}

/** Apoderado: asistencia de los últimos 30 días y puntajes de simulacros de cada hijo vinculado. */
async function seguimiento() {
  if (account.rol !== 'APODERADO') return empty('Esta sección está disponible para apoderados.');
  if (!account.hijos.length) return empty('Todavía no tienes alumnos vinculados.');
  const datos = await Promise.all(account.hijos.map(async h => ({
    alumno: h,
    asistencia: await api(`/apoderado/hijos/${h.id}/asistencia`),
    resultados: await api(`/apoderado/hijos/${h.id}/resultados`)
  })));
  const bloque = ({ alumno, asistencia, resultados }) => {
    const filasA = asistencia.map(r => `<tr><td>${esc(fechaSimulacro.format(new Date(r.fecha)))}</td><td>${badge(r.estado)}</td></tr>`).join('');
    const filasR = resultados.map(r => `<tr><td>${esc(r.nombre)}</td><td>${esc(fechaSimulacro.format(new Date(r.fecha)))}</td><td><strong>${esc(Number(r.puntaje).toFixed(1))}</strong> / 20</td></tr>`).join('');
    return `<article class="panel"><h2>${esc(alumno.email)}</h2>
      <h3>Asistencia (últimos 30 días)</h3>
      ${filasA ? `<div class="table-wrap"><table class="table"><thead><tr><th scope="col">Fecha</th><th scope="col">Estado</th></tr></thead><tbody>${filasA}</tbody></table></div>` : empty('Aún no hay asistencia registrada.')}
      <h3 class="mt-4">Resultados de simulacros</h3>
      ${filasR ? `<div class="table-wrap"><table class="table"><thead><tr><th scope="col">Simulacro</th><th scope="col">Fecha</th><th scope="col">Puntaje</th></tr></thead><tbody>${filasR}</tbody></table></div>` : empty('Aún no hay resultados de simulacros.')}</article>`;
  };
  return `<p class="eyebrow">Seguimiento académico</p><h1>Seguimiento de tus alumnos</h1><p class="muted">Asistencia y resultados de simulacros de cada alumno vinculado.</p>${datos.map(bloque).join('')}`;
}

/** Solo ofrece hijos vinculados; el servidor vuelve a comprobar el vínculo en cada consulta. */
async function notificaciones() {
  if (account.rol !== 'APODERADO') return empty('Esta sección está disponible para apoderados.');
  const lists = await Promise.all(account.hijos.map(async h => ({ alumno: h, items: await api(`/apoderado/alumnos/${h.id}/notificaciones`) })));
  return `<p class="eyebrow">Seguimiento académico</p><h1>Notificaciones académicas</h1><p class="muted">Avisos sobre la asistencia de tus alumnos vinculados.</p>${lists.map(({ alumno, items }) => `<article class="panel"><h2>${esc(alumno.email)}</h2>${items.map(n => `<div class="question"><small class="muted">${esc(date(n.fecha))}</small><p class="preserve">${esc(n.descripcion)}</p></div>`).join('') || empty('No tienes notificaciones de este alumno.')}</article>`).join('') || empty('No tienes alumnos vinculados.')}`;
}

/** Conecta únicamente controles de la vista actual con sus operaciones reales. */
function bind(page) {
  const form = (selector, callback) => document.querySelectorAll(selector).forEach(f => { f.onsubmit = event => { event.preventDefault(); if (!validar(f)) return; const values = Object.fromEntries(new FormData(f)); perform(event.submitter, () => callback(values, f)); }; });
  const click = (selector, callback) => document.querySelectorAll(selector).forEach(b => { b.onclick = () => perform(b, () => callback(b)); });
  const agenda = document.querySelector('#schedule');
  if (agenda) bindHorario(agenda, hijo => api(horarioRuta(hijo)));
  const destacado = document.querySelector('#home-spotlight');
  if (destacado) bindInicioDestacado(destacado);
  const resultFilter = document.querySelector('#result-state');
  const topicFilter = document.querySelector('#result-topic');
  if (resultFilter && topicFilter) {
    const filtrar = () => {
      document.querySelector('#result-list').innerHTML = resultsHtml(academicResults.filter(r =>
        (!topicFilter.value || r.tema === topicFilter.value) &&
        (!resultFilter.value || r.correcta === (resultFilter.value === 'correcta'))));
      bind('result-list');
    };
    resultFilter.onchange = topicFilter.onchange = filtrar;
  }
  click('[data-history-solution]', async b => {
    const salida = b.nextElementSibling;
    try {
      const s = await api(`/practicas/preguntas/${b.dataset.historySolution}/solucionario`);
      salida.textContent = [`Respuesta: ${s.respuestaCorrecta}`, s.pasoAPaso, s.explicacionErroresComunes].filter(Boolean).join('\n');
    } catch (e) {
      salida.textContent = e.status === 404 ? 'El docente aún no ha publicado el solucionario.' : e.message;
    }
  });
  document.querySelectorAll('[data-eye]').forEach(b => {
    b.onclick = () => {
      const input = b.parentElement.querySelector('input');
      const ver = input.type === 'password';
      input.type = ver ? 'text' : 'password';
      b.setAttribute('aria-label', ver ? 'Ocultar contraseña' : 'Mostrar contraseña');
      b.setAttribute('aria-pressed', String(ver));
      b.classList.toggle('on', ver);
    };
  });
  const cambioClave = document.querySelector('#change-password');
  if (cambioClave) cambioClave.onsubmit = event => {
    event.preventDefault();
    const error = document.querySelector('#password-error'), ok = document.querySelector('#password-ok');
    const v = Object.fromEntries(new FormData(cambioClave));
    error.textContent = ''; ok.textContent = '';
    if (!v.actual || !v.nueva) { error.textContent = 'Completa todos los campos.'; return; }
    if (v.nueva.length < 8) { error.textContent = 'La contraseña nueva debe tener al menos 8 caracteres.'; return; }
    if (v.nueva !== v.confirmar) { error.textContent = 'Las dos contraseñas nuevas no coinciden.'; return; }
    if (v.nueva === v.actual) { error.textContent = 'La contraseña nueva debe ser distinta de la actual.'; return; }
    return perform(event.submitter, async () => {
      try {
        await api('/cuenta/clave', { method: 'PUT', body: { claveActual: v.actual, claveNueva: v.nueva } });
        cambioClave.reset();
        ok.textContent = 'Tu contraseña fue actualizada.';
      } catch (e) { error.textContent = e.message; }
    });
  };
  const editor = document.querySelector('#profile-edit');
  if (editor) {
    const formulario = editor.querySelector('form');
    const errorEdicion = editor.querySelector('.contact-error');
    const cancelar = editor.querySelector('#cancel-contact');
    document.querySelector('#edit-contact').onclick = () => {
      formulario.reset();
      errorEdicion.textContent = '';
      editor.showModal();
    };
    cancelar.onclick = () => editor.close();
    editor.oncancel = evento => { if (cancelar.disabled) evento.preventDefault(); };

    form('#save-contact', async values => {
      const tarjeta = editor.closest('.profile-interests');
      const estado = tarjeta.querySelector('#profile-saved-status');
      estado.textContent = '';
      errorEdicion.textContent = '';
      cancelar.disabled = true;
      try {
        await api('/cuenta/contacto', { method: 'PUT', body: values });
        if (!editor.isConnected) return;
        for (const [campo, destino] of [['intereses', 'interests'], ['telefono', 'phone']]) {
          const guardado = values[campo].trim();
          formulario.elements[campo].defaultValue = guardado;
          tarjeta.querySelector(`#profile-${destino}-saved`).textContent = guardado || 'Sin registrar';
        }
        editor.close();
        estado.textContent = 'Cambios guardados.';
      } catch (error) {
        errorEdicion.textContent = error.message;
      } finally {
        cancelar.disabled = false;
      }
    });
  }
  // La importación usa multipart real; solo después de la confirmación se vuelve a consultar el banco.
  form('#upload-bulletin', async (_values,f)=>{
    const body=new FormData(f);
    const file=body.get('file');
    if(!file || file.size===0 || file.size>1048576)throw new Error('Selecciona un PDF de hasta 1 MB.');
    body.append('docenteId',String(account.id));
    const imported=await api('/docente/boletin/extraer',{method:'POST',body});
    await render();notice(`${imported.length} preguntas importadas para revisión.`,true);
  });
  click('[data-variant]',async b=>{
    await api(`/docente/preguntas/${b.dataset.variant}/variantes?${query({docenteId:account.id})}`,{method:'POST'});
    // Solo se agrega la variante nueva debajo de su pregunta; el resto de la lista no se recarga.
    const todas=await api(`/docente/preguntas?${query({docenteId:account.id})}`);
    const origen=document.querySelector(`[data-pregunta="${b.dataset.variant}"]`);
    const existentes=new Set([...document.querySelectorAll('[data-pregunta]')].map(e=>e.dataset.pregunta));
    const nuevas=todas.filter(q=>!existentes.has(String(q.id)));
    if(origen&&nuevas.length){origen.insertAdjacentHTML('afterend',bankHtml(nuevas));bind('bank-list');}
    const aviso=document.querySelector(`#aviso-${b.dataset.variant}`);
    if(aviso)aviso.textContent='Variante creada: aparece justo debajo, en estado PENDIENTE.';
  });
  // Solo se actualizan las listas de clases; el formulario y el resto de la página no se recargan.
  const refrescarClases = async mensaje => {
    const lista = await api('/docente/clases');
    const abiertas = lista.filter(c => !c.cerrada).sort((x, y) => x.fin.localeCompare(y.fin));
    const cerradas = lista.filter(c => c.cerrada).sort((x, y) => y.fin.localeCompare(x.fin));
    document.querySelector('#clases-abiertas').innerHTML = abiertas.map(claseHtml).join('') || empty('No hay clases abiertas.');
    document.querySelector('#clases-cerradas').innerHTML = cerradas.map(claseHtml).join('') || empty('Todavía no hay clases cerradas.');
    document.querySelector('#n-abiertas').textContent = abiertas.length;
    document.querySelector('#n-cerradas').textContent = cerradas.length;
    document.querySelector('#aviso-clases').textContent = mensaje;
    bind('clases');
  };
  form('#new-class', async (values, f) => { const s = account.secciones[Number(values.seccion)]; await api('/docente/clases', { method: 'POST', body: { seccionId: s.id, titulo: values.titulo, fin: values.fin + ':00' } }); f.reset(); await refrescarClases('La clase fue programada.'); });
  click('[data-close-class]', async b => { await api(`/docente/clases/${b.dataset.closeClass}/cerrar`, { method: 'PUT' }); await refrescarClases('Asistencia cerrada. Los avisos están disponibles para los apoderados vinculados.'); });
  click('[data-class-students]', async b => {
    const alumnos = await api(`/docente/clases/${b.dataset.classStudents}/alumnos`);
    document.querySelector(`#class-${b.dataset.classStudents}`).innerHTML = alumnos.map(a => `<div class="d-flex justify-content-between align-items-center question"><span>${esc([a.first_name, a.last_name].filter(Boolean).join(' ') || a.email)}</span>${a.presente ? badge('PRESENTE') : b.dataset.classClosed === 'true' ? badge('FALTA') : `<span class="d-flex align-items-center gap-3"><small class="muted">Sin registrar: se contará falta al cerrar</small><button class="btn btn-outline-secondary" data-presente="${a.id}" data-class-id="${b.dataset.classStudents}">Registrar presente</button></span>`}</div>`).join('') || empty('No hay alumnos matriculados.');
    bind('attendance-list');
  });
  click('[data-presente]', async b => { await api(`/docente/clases/${b.dataset.classId}/presentes/${b.dataset.presente}`, { method: 'PUT' }); b.parentElement.replaceWith(Object.assign(document.createElement('span'), { innerHTML: badge('PRESENTE') })); });
  const continuar = document.querySelector('#resume-practice');
  if (continuar) continuar.onclick = () => mostrarPractica(document.querySelector('#questions'), practicaActiva);
  click('#close-practice', async b => {
    if (!window.confirm('¿Cerrar esta práctica? Las respuestas enviadas seguirán en Resultados. Podrás iniciar otra práctica.')) return;
    await api(`/alumno/tandas/${practicaActiva.id}/cerrar`, { method: 'PUT' });
    if (b.isConnected) await render();
  });
  form('#start-practice', async (values, formulario) => {
    const alumno = account;
    const estado = await api('/alumno/tandas', { method: 'POST',
      body: { cursoId: Number(values.cursoId), dificultad: values.dificultad } });
    if (account !== alumno) return;
    practicaActiva = estado;
    if (!formulario.isConnected) { await render(); return; }
    formulario.remove();
    mostrarPractica(document.querySelector('#questions'), estado);
  });
  form('#practice-search', async values => {
    const panel = document.querySelector('#questions');
    const preguntas = await api(`/practicas/preguntas?${query(values)}`);
    if (!panel.isConnected) return;
    panel.innerHTML = preguntas.length ? '<p><a href="#acceso">Inicia sesión para resolver la práctica</a></p>'
      + preguntas.map(p => `<article class="panel"><h2>${esc(p.enunciado)}</h2>
        <ol type="A">${p.opciones.map(o => `<li>${esc(o)}</li>`).join('')}</ol></article>`).join('')
      : empty('No hay preguntas publicadas para este tema y dificultad.');
  });
  const nuevaConsulta = document.querySelector('#new-doubt');
  if (nuevaConsulta) {
    const { curso, seccion, tema } = nuevaConsulta.elements;
    curso.onchange = () => {
      const opciones = account.secciones.map((s, i) => ({ ...s, i }))
        .filter(s => String(s.curso_id) === curso.value && s.docente_id && s.docente);
      seccion.innerHTML = '<option value="">Selecciona tu docente</option>' + opciones.map(s =>
        `<option value="${s.i}">${esc(s.docente)} · Sección ${esc(s.nombre)}</option>`).join('');
      seccion.disabled = tema.disabled = !opciones.length;
      const nombre = curso.selectedOptions[0]?.text;
      const temas = new Map([
        ['Matemática', ['Álgebra', 'Geometría', 'Aritmética']],
        ['Física', ['Cinemática', 'Dinámica', 'Energía']],
        ['Química', ['Enlaces químicos', 'Reacciones', 'Soluciones']],
        ['Comunicación', ['Comprensión lectora', 'Lenguaje', 'Literatura', 'Argumentación']],
      ]).get(nombre) ?? [];
      tema.innerHTML = '<option value="">Selecciona un tema</option>' +
        [...temas, 'Ejercicios y prácticas', 'Clase y materiales', 'Otra consulta'].map(t => `<option>${esc(t)}</option>`).join('');
      nuevaConsulta.querySelector('button').disabled = !opciones.length;
    };
  }
  form('#new-doubt', async (values, f) => {
    const s = account.secciones[Number(values.seccion)];
    await api('/alumno/dudas', { method: 'POST', body: { docenteId: s.docente_id, seccionId: s.id, tema: values.tema, texto: values.texto } });
    // Solo se actualiza el historial y se limpia el formulario; la página no se recarga.
    const lista = document.querySelector('#doubts');
    const dudas = await api('/alumno/dudas');
    const filtro = document.querySelector('#doubt-state')?.value;
    lista.innerHTML = dudas.filter(d => !filtro || estadoConsulta(d) === filtro).map(d => doubtRow(d)).join('') || empty('No hay consultas con este estado.');
    bind('doubts');
    f.reset();
    f.elements.curso.onchange?.();
    let aviso = f.querySelector('.aviso-envio');
    if (!aviso) { aviso = document.createElement('p'); aviso.className = 'aviso-envio muted mt-2'; aviso.setAttribute('role', 'status'); f.append(aviso); }
    aviso.textContent = 'Tu consulta fue registrada y aparece al inicio del historial.';
  });
  const doubtState = document.querySelector('#doubt-state');
  if (doubtState) doubtState.onchange = () => perform(doubtState, async () => {
    const lista = document.querySelector('#doubts');
    const dudas = await api('/alumno/dudas');
    if (!lista.isConnected) return;
    lista.innerHTML = dudas.filter(d => !doubtState.value || estadoConsulta(d) === doubtState.value)
      .map(d => doubtRow(d)).join('') || empty('No hay consultas con este estado.');
    bind('doubt-list');
  });
  const groupSearch = document.querySelector('#group-search');
  if (groupSearch) {
    const update = () => { document.querySelector('#groups').innerHTML = groupsHtml(window.umbralGroups, groupSearch.value, document.querySelector('#group-state').value); bind('group-list'); };
    groupSearch.oninput = update;
    document.querySelector('#group-state').onchange = update;
  }
  const prefix = account.rol === 'DOCENTE' ? '/docente' : '/alumno';
  click('[data-answer]', async b => { const r = await api(`/alumno/dudas/${b.dataset.answer}/respuesta`); document.querySelector(`#detail-${b.dataset.answer}`).textContent = r.texto; });
  click('[data-history]', async b => { const history = await api(`${prefix}/dudas/${b.dataset.history}/historial`); const detalle = document.querySelector(`#detail-${b.dataset.history}`); if (!detalle) return; detalle.innerHTML = `<ol class="doubt-timeline">${history.map(h => `<li><strong>${esc(({ REGISTRADA: 'Consulta enviada', RESPONDIDA: 'Respuesta del docente', RESUELTA: 'Consulta resuelta' })[h.evento] ?? h.evento)}</strong><small>${esc(date(h.fecha))}</small></li>`).join('')}</ol>`; });
  // Refresca solo el grupo (docente) o solo la lista (alumno) afectado; la página no se recarga.
  const refrescarConsultas = async origen => {
    const art = origen.closest('[data-grupo]');
    if (art) {
      const id = art.dataset.grupo;
      const dudas = await api(`/docente/dudas/grupos/${id}`);
      const g = window.umbralGroups.find(x => String(x.id) === id);
      Object.assign(g, { dudas });
      const abierto = art.querySelector('details')?.open;
      art.outerHTML = groupsHtml([g]);
      const nuevo = document.querySelector(`[data-grupo="${id}"]`);
      if (abierto) nuevo.querySelector('details').open = true;
      bind('group-list');
      return nuevo;
    }
    const lista = document.querySelector('#doubts');
    const dudas = await api('/alumno/dudas');
    const filtro = document.querySelector('#doubt-state')?.value;
    lista.innerHTML = dudas.filter(d => !filtro || estadoConsulta(d) === filtro).map(d => doubtRow(d)).join('') || empty('No hay consultas con este estado.');
    bind('doubts');
    return lista;
  };
  click('[data-resolve]', async b => { await api(`${prefix}/dudas/${b.dataset.resolve}/resolver`, { method: 'PUT' }); const el = await refrescarConsultas(b); const aviso = document.createElement('p'); aviso.className = 'muted mt-2'; aviso.setAttribute('role', 'status'); aviso.textContent = 'La consulta quedó resuelta.'; el.prepend(aviso); });
  form('[data-group-response]', async (values, f) => { await api(`/docente/dudas/grupos/${f.dataset.groupResponse}/respuestas`, { method: 'POST', body: values }); const el = await refrescarConsultas(f); const aviso = document.createElement('p'); aviso.className = 'muted mt-2'; aviso.setAttribute('role', 'status'); aviso.textContent = 'La respuesta se guardó para las consultas del grupo.'; el.append(aviso); });
  click('[data-group-history]', async b => { const responses = await api(`/docente/dudas/grupos/${b.dataset.groupHistory}/respuestas`); document.querySelector(`#group-history-${b.dataset.groupHistory}`).textContent = responses.map(r => `${date(r.fecha)}\n${r.texto}`).join('\n\n') || 'Todavía no hay respuestas.'; });
  form('#bank-search', async values => { const qs = await api(`/docente/preguntas?${query({ ...values, docenteId: account.id })}`); document.querySelector('#bank-list').innerHTML = bankHtml(qs); bind('bank-list'); });
  form('[data-question]', async (v, f) => {
    const opciones = v.opciones.split('\n').map(o => o.trim()).filter(Boolean);
    if (opciones.length < 2 || !opciones.includes(v.respuestaCorrecta)) throw new Error('Introduce al menos dos opciones y una respuesta correcta que coincida con una opción.');
    await api(`/docente/preguntas/${f.dataset.question}/aprobar`, { method: 'PUT', body: { ...v, opciones } });
    const art = f.closest('article');
    const insignia = art.querySelector('.status');
    insignia.textContent = 'APROBADA'; insignia.classList.remove('pending');
    if (event_submitter(f)) event_submitter(f).dataset.textoFinal = 'Guardar cambios';
    art.querySelector('.d-flex h2').textContent = v.tema;
    art.querySelector(`#aviso-${f.dataset.question}`).textContent = 'Cambios guardados. La pregunta está aprobada.';
  });
  form('[data-reject]', async (values, f) => {
    const r = await api(`/docente/preguntas/${f.dataset.reject}/rechazar`, { method: 'PUT', body: values });
    // Solo cambia esta pregunta; la lista no se recarga.
    const art = f.closest('article');
    const insignia = art.querySelector('.status');
    insignia.textContent = r?.estado || 'RECHAZADA'; insignia.classList.remove('pending');
    art.querySelector(`#aviso-${f.dataset.reject}`).textContent = `Pregunta rechazada. Motivo: ${values.motivoRechazo}`;
    f.querySelectorAll('input, button').forEach(e => { e.disabled = true; });
  });
  click('[data-solution]', async b => {
    const id = b.dataset.solution, salida = document.querySelector(`#solution-${id}`);
    let existente = null;
    try { existente = await api(`/docente/preguntas/${id}/solucionario`); } catch { /* aún no existe: se genera */ }
    const s = existente ?? await api(`/docente/preguntas/${id}/solucionario`, { method: 'POST' });
    salida.innerHTML = `<p><strong>${existente ? 'Ya tiene solucionario' : 'Solucionario generado'}</strong> · ${esc(s.estado)}</p><p class="preserve">${esc(s.pasoAPaso)}</p>`;
    b.dataset.listo = '1'; b.dataset.textoFinal = 'Solucionario generado';
  });
  click('[data-review-solution]', async b => {
    const s = await api(`/docente/preguntas/${b.dataset.reviewSolution}/solucionario`);
    document.querySelector(`#solution-${b.dataset.reviewSolution}`).innerHTML = `<p>${esc(s.estado)}</p><p class="preserve">${esc(s.pasoAPaso)}</p>${s.estado === 'BORRADOR' ? button('Aprobar solucionario revisado', `data-approve-solution="${s.id}"`) : ''}`;
    bind('solution-review');
    const generar = b.closest('form')?.querySelector('[data-solution]');
    if (generar) { generar.disabled = true; generar.dataset.listo = '1'; generar.dataset.textoFinal = 'Solucionario generado'; generar.textContent = 'Solucionario generado'; }
  });
  click('[data-approve-solution]', async b => {
    await api(`/docente/solucionarios/${b.dataset.approveSolution}/aprobar`, { method: 'PUT' });
    b.parentElement.querySelector('p').textContent = 'APROBADO';
    const message = document.createElement('p');
    message.textContent = 'Solucionario aprobado.';
    b.replaceWith(message);
  });
  form('#approve-solution', async values => { const s = await api(`/docente/solucionarios/${Number(values.id)}/aprobar`, { method: 'PUT' }); document.querySelector('#solution-review').textContent = `Solucionario ${s.id} · ${s.estado}\n${s.pasoAPaso}`; });
  form('#weekly', async values => {
    const salida = document.querySelector('#weekly-result');
    const [resumen, alumnos] = await cargarActividad(lunesDeSemana(values.semana));
    if (salida.isConnected) salida.innerHTML = summaryHtml(resumen, alumnos);
  });
  form('#section-results', async values => { const s = account.secciones[Number(values.seccion)]; const topics = await api(`/docente/secciones/${s.id}/temas-debiles`); document.querySelector('#weak-topics').innerHTML = topics.length ? `<table class="table"><thead><tr><th>Tema</th><th>Errores registrados</th></tr></thead><tbody>${topics.map(t => `<tr><td>${esc(t.tema)}</td><td>${esc(t.cantidadErrores)}</td></tr>`).join('')}</tbody></table>` : empty('Todavía no hay temas por reforzar registrados.'); });
  click('#download-pdf', async () => { const f = document.querySelector('#section-results'); const s = account.secciones[Number(new FormData(f).get('seccion'))]; const blob = await api(`/docente/secciones/${s.id}/rendimiento.pdf`, { blob: true }); const url = URL.createObjectURL(blob); const a = document.createElement('a'); a.href = url; a.download = `rendimiento-seccion-${s.id}.pdf`; a.click(); setTimeout(() => URL.revokeObjectURL(url), 1000); });
  form('#calendar-search', async values => {
    if (values.desde > values.hasta) throw new Error('La fecha final debe ser igual o posterior a la inicial.');
    const lista = document.querySelector('#calendar-list');
    const eventos = await api(rutaCalendario(values.alumno, values.desde, values.hasta));
    if (lista.isConnected) lista.innerHTML = eventosHtml(eventos);
  });
}

/** Rutas públicas y privadas: los enlaces protegidos piden acceso y conservan la autorización del servidor. */
function navigate(){
  const path=location.hash.slice(1);
  if(account && account.rol!=='VISITANTE'){render();return;}
  if(path==='practicas'){account={rol:'VISITANTE',email:'Catálogo público',secciones:[],hijos:[]};render();}
  else if(['acceso','consultas','resultados','calendario','cuenta','dudas','sesion','reportes','horario'].includes(path)){login();}
  else if(path==='herramientas'){if(!document.querySelector('#herramientas'))publicHome(); document.querySelector('#herramientas')?.scrollIntoView({behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'});}
  else publicHome();
}
async function cargarCuenta() {
  account = await api('/cuenta');
  practicaActiva = null;
}

async function start() { await cargarCuenta(); await render(); }
window.addEventListener('hashchange', navigate);
window.addEventListener('session-expired', login);
if (session.get()) start().catch(error => { login(); notice(error.message); }); else navigate();
