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

// La cuenta confirmada por el backend decide las vistas; ocultar enlaces no sustituye sus permisos.
const app = document.querySelector('#app');
let account;
let generation = 0;
let disposeLanding=()=>{};
// La limpieza es idempotente: Bootstrap no debe disponer dos veces el mismo carrusel.
function clearLanding(){const dispose=disposeLanding;disposeLanding=()=>{};dispose();}
const roles = { DOCENTE: 'Docente', ALUMNO: 'Alumno', APODERADO: 'Apoderado', ADMIN: 'Administrador',
  COORDINADOR: 'Coordinador académico', VISITANTE: 'Visitante' };
const gestion = rol => rol === 'ADMIN' || rol === 'COORDINADOR';
const panelAdministrativo = import.meta.env.VITE_ADMIN_URL || 'http://localhost:5173';
const portadaUmbral = import.meta.env.VITE_PORTADA_URL || 'http://127.0.0.1:5170';
const minutosPractica = 20;
function aplicarTema(tema) {
  document.documentElement.dataset.tema = tema === 'oscuro' ? 'oscuro' : 'claro';
}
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
      element.disabled = false;
      element.removeAttribute('aria-busy');
      if (isButton) element.innerHTML = original;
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
  app.innerHTML = `<main class="access-page"><section class="access-visual"><a href="${esc(portadaUmbral)}" class="wordmark">${marca()} UMBRAL</a><img src="/images/estudio.webp" alt="Apuntes de estudio para la preparación universitaria" width="1280" height="740"><div class="umbral-arco" aria-hidden="true"><div class="umbral-arco-interior"><i></i></div><div class="umbral-arco-linea"></div></div><div class="access-copy"><p class="eyebrow">Tu camino a la universidad</p><h2>Tu esfuerzo de hoy.<br>Tu siguiente oportunidad.</h2><p>Retoma tus prácticas y sigue avanzando hacia tu meta.</p></div></section><section class="access-form"><a class="back-link" href="${esc(portadaUmbral)}">← Volver a la portada</a><p class="eyebrow">Campus académico</p><h1>Qué bueno verte.</h1><p class="muted">Acceso para alumnos y docentes.</p><div id="notice" aria-live="polite"></div><form id="login"><label for="usuario">Correo electrónico o usuario</label><input id="usuario" class="form-control" name="usuario" required maxlength="254" autocomplete="username" autocapitalize="none" spellcheck="false"><label for="password" class="mt-4">Contraseña</label><div class="password-field"><input id="password" class="form-control" name="password" type="password" required maxlength="128" autocomplete="current-password"><button id="toggle-password" type="button" aria-label="Mostrar contraseña" aria-pressed="false">Mostrar</button></div>${button('Iniciar sesión', 'id="login-submit" type="submit"')}</form><p class="muted small mt-4">Si necesitas recuperar tu acceso, comunícate con la administración de tu academia.</p><div class="access-links"><a href="#practicas">Prácticas públicas ${icon('arrow')}</a><a href="${esc(panelAdministrativo)}">Gestión y familias ${icon('arrow')}</a></div></section></main>`;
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
      const access=await api('/auth/login',{method:'POST',body:{...values,canal:'CAMPUS'}});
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
  const accesos = {
    ALUMNO: [['cursos', 'Cursos'], ['practicas', 'Prácticas'], ['consultas', 'Mis consultas'], ['resultados', 'Resultados'], ['calendario', 'Simulacros'], ['asistencia', 'Asistencia']],
    DOCENTE: [['cursos', 'Cursos'], ['consultas', 'Consultas académicas'], ['clases', 'Clases y asistencia'], ['banco', 'Banco de preguntas'], ['resultados', 'Resultados'], ['reportes', 'Reportes académicos']],
    APODERADO: [['resultados', 'Prácticas'], ['asistencia', 'Asistencia'], ['calendario', 'Calendario'], ['notificaciones', 'Notificaciones']],
    ADMIN: [['gestion', 'Gestión académica']],
    COORDINADOR: [['gestion', 'Gestión académica']],
    VISITANTE: [['practicas', 'Prácticas'], ['acceso', 'Ingresar']],
  };
  const links = [['inicio', 'Inicio'], ...accesos[account.rol]];
  if (!gestion(account.rol) && account.rol !== 'VISITANTE') links.push(['horario', 'Horario']);
  if (account.rol !== 'VISITANTE') links.push(['cuenta', 'Mi cuenta']);
  app.innerHTML = `<div class="shell"><aside class="sidebar"><div><div class="brand">${marca()} UMBRAL</div><div class="eyebrow mt-2">Campus académico</div></div><nav aria-label="Navegación principal">${links.map(([id, label]) => `<a href="#${id}" class="${page === id ? 'active' : ''}" ${page === id ? 'aria-current="page"' : ''}>${label}</a>`).join('')}</nav><footer>Tu siguiente paso,<br>cada día más cerca.</footer></aside><div class="workspace"><header class="topbar"><div>${esc(roles[account.rol])}<br><small>${esc(account.email)}</small></div><button id="logout" class="btn btn-outline-secondary">Cerrar sesión</button></header><main><div id="notice" aria-live="polite"></div><section id="content" aria-live="polite"></section></main></div></div>`;
  document.querySelector('#logout').textContent=account.rol==='VISITANTE'?'Iniciar sesión':'Cerrar sesión';
  if (account.rol !== 'VISITANTE') {
    const salir = document.querySelector('#logout');
    const modo = document.createElement('button');
    modo.type = 'button';
    modo.className = 'btn btn-outline-secondary';
    const etiqueta = () => modo.textContent = account.perfil.tema_campus === 'oscuro' ? 'Modo claro' : 'Modo oscuro';
    etiqueta();
    const acciones = document.createElement('div');
    acciones.className = 'topbar-actions';
    salir.replaceWith(acciones);
    acciones.append(modo, salir);
    modo.onclick = () => perform(modo, async () => {
      const perfil = account.perfil;
      const tema = perfil.tema_campus === 'oscuro' ? 'claro' : 'oscuro';
      await api('/cuenta/tema', { method: 'PUT', body: { tema } });
      perfil.tema_campus = tema;
      if (account?.perfil === perfil) {
        aplicarTema(tema);
        render();
      }
    });
  }
  document.querySelector('#logout').onclick = () => { session.clear(); limpiarResultados(); history.replaceState(null,'',account.rol==='VISITANTE'?'#acceso':'#portada'); if(account.rol==='VISITANTE')login();else publicHome(); };
}

let practicaActiva = null;

/** Descarta respuestas de una navegación anterior para que no sobrescriban otra pantalla. */
async function render() {
  if (!account) return;
  const current = ++generation;
  const [route = 'inicio'] = (location.hash.slice(1) || 'inicio').split('?');
  const page = ({ dudas: 'consultas', sesion: 'cuenta' })[route] || route;
  if(page==='portada' || (page==='inicio' && account.rol==='VISITANTE')){publicHome();return;}
  if (page === 'acceso') { login(); return; }
  shell(page);
  const content = document.querySelector('#content');
  content.innerHTML = '<p role="status">Cargando información académica…</p>';
  try {
    const html = await ({ inicio: home, cursos, practicas, consultas, banco, resultados, calendario, asistencia, horario, cuenta, clases, notificaciones, gestion: panelGestion, reportes:()=>reportes(account) }[page] || home)();
    if (current !== generation) return;
    content.innerHTML = html;
    // Las respuestas se consultan de nuevo al navegar para reflejar su persistencia real.
    bind(page);
    // HU41: la descarga nueva convive con los reportes anteriores y conserva su ruta PDF.
    if(page==='reportes')bindReportes(account);
    content.tabIndex = -1;
    content.focus({ preventScroll: true });
    window.scrollTo({ top: 0, behavior: 'instant' });
    document.title = `UMBRAL · ${content.querySelector('h1')?.textContent || 'Campus académico'}`;
  } catch (error) { if (current === generation) { content.innerHTML = empty('No se pudo cargar esta sección.'); notice(error.message); } }
}

async function home() {
  let metrics = '';
  if (account.rol === 'ALUMNO') {
    const doubts = await api('/alumno/dudas');
    metrics = [['Consultas registradas', doubts.length], ['Pendientes', doubts.filter(d => d.estado === 'PENDIENTE').length], ['Resueltas', doubts.filter(d => d.estado === 'RESUELTA').length]].map(([label, value]) => `<article class="panel"><p class="eyebrow">${label}</p><div class="metric">${value}</div></article>`).join('');
  } else if (account.rol === 'DOCENTE') {
    const groups = await api('/docente/dudas/grupos');
    metrics = `<article class="panel"><p class="eyebrow">Temas de consulta</p><div class="metric">${groups.length}</div></article><article class="panel"><p class="eyebrow">Secciones asignadas</p><div class="metric">${account.secciones.length}</div></article>`;
  } else if (account.rol === 'APODERADO') metrics = `<article class="panel"><p class="eyebrow">Alumnos vinculados</p><div class="metric">${account.hijos.length}</div></article>`;
  const tools=account.rol==='ALUMNO'?[['book','Prácticas','Refuerza un tema y resuelve tu siguiente pregunta.','practicas'],['chat','Mis consultas','Revisa las respuestas y continúa aprendiendo.','consultas'],['chart','Mis resultados','Revisa tus respuestas y el historial de tus prácticas.','resultados'],['calendar','Horario de clases','Consulta tus aulas y horas por día.','horario'],['calendar','Simulacros','Consulta las próximas fechas.','calendario']]:account.rol==='DOCENTE'?[['chat','Consultas académicas','Atiende los temas que necesitan tus alumnos.','consultas'],['book','Banco de preguntas','Revisa y publica material académico.','banco'],['calendar','Clases y asistencia','Organiza tus clases y registra la presencia.','clases'],['chart','Resultados y reportes','Consulta estadísticas y descarga informes.','resultados'],['chart','Reportes académicos','Consulta y exporta el rendimiento de tu sección.','reportes']]:[['calendar','Calendario','Consulta los simulacros de alumnos vinculados.','calendario'],['bell','Notificaciones','Revisa avisos académicos de asistencia.','notificaciones']];
  const herramientas = gestion(account.rol)
    ? [['calendar', 'Gestión académica', 'Abre el panel donde se gestionan matrículas y horarios.', 'gestion'],
       ['book', 'Mi cuenta', 'Revisa tus datos de contacto.', 'cuenta']]
    : account.rol === 'APODERADO'
      ? [['chart', 'Prácticas', 'Sigue el progreso de tus alumnos vinculados.', 'resultados'],
         ['calendar', 'Horario de clases', 'Consulta los horarios y las aulas.', 'horario'],
         ['chart', 'Asistencia', 'Revisa el registro por clase.', 'asistencia'], ...tools,
         ['book', 'Mi cuenta', 'Revisa tus datos de contacto.', 'cuenta']]
      : [['book', 'Cursos', 'Encuentra tus materias y sus recursos.', 'cursos'], ...tools];
  const saludo = account.perfil?.nombres?.trim();
  return `<p class="eyebrow">Tu espacio académico · ${esc(roles[account.rol])}</p>
    <h1>${saludo ? `Hola, ${esc(saludo)}.` : 'Bienvenido a UMBRAL.'}</h1>
    ${inicioDestacado(account.rol)}<div class="cards">${metrics}</div>
    <div class="section-intro mt-5"><h2>Tus herramientas académicas</h2></div>
    <div class="tool-grid">${herramientas.map(([symbol, title, texto, href]) => `<article class="tool-card">
      <span class="tool-icon" aria-hidden="true">${icon(symbol)}</span><h3>${title}</h3><p>${texto}</p>
      <a href="#${href}" aria-label="Abrir ${title}">Abrir ${icon('arrow')}</a>
    </article>`).join('')}</div>`;
}

async function cursos() {
  if (account.rol === 'ALUMNO') return catalogoCursos(await api('/alumno/tandas/cursos'), account.rol);
  if (account.rol === 'DOCENTE') {
    const asignados = new Map();
    const nombre = [account.perfil.nombres, account.perfil.apellidos].filter(Boolean).join(' ') || account.email;
    for (const s of account.secciones) {
      if (!asignados.has(s.curso_id)) asignados.set(s.curso_id, { id: s.curso_id, nombre: s.curso, secciones: [] });
      asignados.get(s.curso_id).secciones.push({ nombre: s.nombre, docentes: [nombre] });
    }
    return catalogoCursos([...asignados.values()], account.rol);
  }
  return empty('Esta sección está disponible para alumnos y docentes.');
}

function panelGestion() {
  if (!gestion(account.rol)) return empty('Esta sección está disponible para administración y coordinación.');
  return `<h1>Gestión académica</h1><article class="panel"><h2>Panel de administración</h2>
    <p>Gestiona las matrículas, secciones y horarios desde el panel académico.</p>
    <a class="btn btn-primary" href="${esc(panelAdministrativo)}">Abrir panel académico ${icon('arrow')}</a></article>`;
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
  const secciones = [...new Map(account.secciones.map(s => [s.id, s])).values()];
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
    </section><section class="panel"><h2>${account.rol === 'APODERADO' ? 'Alumnos vinculados' : 'Cursos y secciones'}</h2>
    ${account.rol === 'APODERADO'
      ? account.hijos.map(h => `<div class="profile-row"><strong>${esc(h.nombre || h.email)}</strong><span>${esc(h.email)}</span></div>`).join('') || empty('No tienes alumnos vinculados.')
      : secciones.map(s => `<div class="profile-row"><strong>${esc(s.curso)}</strong><span>Sección ${esc(s.nombre)}</span></div>`).join('') || empty('No tienes secciones asignadas.')}
    </section></div>
    ${account.rol === 'ALUMNO' ? `<section class="panel"><h2>Apoderados vinculados</h2>
      ${(account.responsables ?? []).map(r => `<div class="profile-row"><strong>${esc(r.nombre || 'Apoderado')}</strong>
        <span>${esc(r.telefono || 'Teléfono sin registrar')}</span></div>`).join('') || empty('No tienes apoderados vinculados.')}</section>` : ''}`;
}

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
    const elegido = new URLSearchParams(location.hash.split('?')[1]).get('curso');
    return `<h1>Prácticas</h1><div class="practice-intro"><div><h2>Entrena para tu admisión</h2>
      <p>Elige un curso y un nivel. Te preparamos una ronda al azar.</p></div>
      <dl><div><dt>Preguntas</dt><dd>10</dd></div><div><dt>Tiempo sugerido</dt><dd>${minutosPractica} min</dd></div></dl></div>
      ${cursos.length ? `<form id="start-practice" class="panel filters practice-filters">
      <label>Curso<select class="form-select" name="cursoId" required><option value="">Elige tu curso</option>
      ${cursos.map(c => `<option value="${c.id}" ${String(c.id) === elegido ? 'selected' : ''}>${esc(c.nombre)}</option>`).join('')}</select></label>
      <label>Nivel<select class="form-select" name="dificultad"><option value="FACIL">Fácil</option><option value="INTERMEDIO">Intermedio</option><option value="DIFICIL">Difícil</option></select></label>
      ${button('Iniciar práctica', 'type="submit"')}</form>` : empty('No tienes cursos con matrícula activa.')}
      <div id="questions"></div>`;
  }
  return `<p class="eyebrow">Aprende a tu ritmo</p><h1>Prácticas</h1><p class="muted">Elige un tema y pon a prueba lo que aprendiste.</p><form id="practice-search" class="panel filters">${field('Tema', 'tema', 'text', 'required maxlength="255" placeholder="Nombre del tema"')}<label>Dificultad<select class="form-select" name="dificultad">${levels}</select></label>${button('Buscar preguntas')}</form><div id="questions">${empty('Selecciona un tema para comenzar.')}</div>`;
}

const estadoConsulta = d => d.estado === 'PENDIENTE' && d.respuestaId ? 'RESPONDIDA' : d.estado;

function doubtRow(d, teacher = false) {
  return `<article class="question doubt-entry" data-estado="${estadoConsulta(d)}"><div class="d-flex justify-content-between gap-3">${badge(estadoConsulta(d))}<small class="muted">${esc(date(d.fecha))}</small></div>${d.tema ? `<h3 class="mt-3">${esc(d.tema)}</h3>` : ''}<p class="preserve mt-3">${esc(d.texto)}</p><div class="actions">${d.respuestaId && !teacher ? button('Ver respuesta', `data-answer="${d.id}"`) : ''}${d.respuestaId && d.estado !== 'RESUELTA' ? button('Marcar como resuelta', `data-resolve="${d.id}"`) : ''}<button class="btn btn-outline-secondary" data-history="${d.id}">Ver historial</button></div><div id="detail-${d.id}" class="mt-3 preserve"></div></article>`;
}

async function consultas() {
  if (account.rol === 'ALUMNO') {
    const doubts = await api('/alumno/dudas');
    const cursos = [...new Map(account.secciones.map(s => [s.curso_id, s.curso])).entries()];
    const disponibles = account.secciones.some(s => s.docente_id && s.docente);
    const pendientes = doubts.filter(d => estadoConsulta(d) === 'PENDIENTE').length;
    return `<div class="section-banner">${icon('chat')}<div><h1>Mis consultas académicas</h1><p>Envía tus dudas y revisa las respuestas de tus docentes.</p></div>
      <strong>${pendientes} pendientes</strong></div>
      <article class="panel consult-form"><h2>Nueva consulta</h2>${disponibles ? `<form id="new-doubt">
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
  return `<div class="section-banner">${icon('chat')}<div><h1>Centro de consultas académicas</h1><p>Revisa las dudas de tus secciones y responde por tema.</p></div>
    <strong>${groups.length} temas</strong></div><div class="panel filters consult-form">${field('Buscar tema', 'tema', 'search', 'id="group-search"')}<label>Estado<select id="group-state" class="form-select">${states}</select></label></div><div id="groups">${groupsHtml(details)}</div>`;
}

function groupsHtml(groups, term = '', state = '') {
  const visible = groups.filter(g => g.tema.toLocaleLowerCase().includes(term.toLocaleLowerCase()) && (!state || g.dudas.some(d => estadoConsulta(d) === state)));
  return visible.map(g => `<article class="panel"><div class="d-flex justify-content-between"><h2>${esc(g.tema)}</h2><span class="status">${g.dudas.length} consultas</span></div><p class="muted">${esc(account.secciones.find(s => s.id === g.seccionId)?.nombre || 'Sección asignada')} · ${g.dudas.filter(d => estadoConsulta(d) === 'PENDIENTE').length} pendientes</p><details><summary>Ver preguntas relacionadas</summary>${g.dudas.filter(d => !state || estadoConsulta(d) === state).map(d => doubtRow(d, true)).join('')}<button class="btn btn-outline-secondary mt-2" data-group-history="${g.id}">Ver respuestas del grupo</button><div id="group-history-${g.id}" class="preserve mt-3"></div></details>${g.dudas.some(d => d.estado === 'PENDIENTE' && !d.respuestaId) ? `<form data-group-response="${g.id}" class="mt-4"><label class="w-100">Respuesta para las consultas sin atender<textarea class="form-control" name="texto" required maxlength="10000" rows="3"></textarea></label>${button('Enviar respuesta al grupo')}</form>` : '<p class="muted mt-3">Las consultas de este grupo ya fueron atendidas.</p>'}</article>`).join('') || empty('No hay consultas para estos filtros.');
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

function bankHtml(questions) {
  return questions.map(p => `<article class="panel"><div class="d-flex justify-content-between"><h2>${esc(p.tema)}</h2>${badge(p.estado)}</div><form data-question="${p.id}"><label class="w-100">Enunciado<textarea class="form-control" name="enunciado" required>${esc(p.enunciado)}</textarea></label><div class="filters mt-2">${field('Tema', 'tema', 'text', `required value="${esc(p.tema)}"`)}<label>Dificultad<select class="form-select" name="dificultad">${['FACIL', 'INTERMEDIO', 'DIFICIL'].map(l => `<option ${l === p.dificultad ? 'selected' : ''}>${l}</option>`).join('')}</select></label></div><label class="w-100 mt-3">Opciones (una por línea)<textarea class="form-control" name="opciones" required>${esc(p.opciones.join('\n'))}</textarea></label>${field('Respuesta correcta', 'respuestaCorrecta', 'text', `required value="${esc(p.respuestaCorrecta)}"`)}<div class="actions">${button('Guardar y aprobar')}<button type="button" class="btn btn-outline-secondary" data-solution="${p.id}">Generar solucionario</button><button type="button" class="btn btn-outline-secondary" data-review-solution="${p.id}">Revisar solucionario</button><button type="button" class="btn btn-outline-secondary" data-variant="${p.id}">Crear variante de ecuación</button></div></form><form data-reject="${p.id}" class="filters mt-3">${field('Motivo de rechazo', 'motivoRechazo', 'text', 'required maxlength="255"')}<button class="btn btn-outline-danger">Rechazar</button></form><div id="solution-${p.id}" class="preserve mt-3"></div></article>`).join('') || empty('No se encontraron preguntas.');
}

async function resultados() {
  if (account.rol === 'ALUMNO') {
    const rondas = await api('/alumno/tandas/historial');
    const correctas = rondas.reduce((total, r) => total + r.correctas, 0);
    const total = rondas.reduce((suma, r) => suma + r.total, 0);
    return `<h1>Mis resultados</h1><section class="panel"><h2>Resumen de prácticas</h2>
      <dl class="activity-metrics"><div><dt>Rondas completadas</dt><dd class="metric">${rondas.length}</dd></div>
      <div><dt>Correctas</dt><dd class="metric">${correctas}</dd></div>
      <div><dt>Por reforzar</dt><dd class="metric">${total - correctas}</dd></div></dl></section>
      <section class="panel"><h2>Historial de prácticas</h2>
        <div class="history-list">${rondas.map(r => `<details class="round-history">
          <summary><span><strong>Práctica de ${esc(r.curso)}</strong>
            <small>${esc(date(r.fecha))} · ${esc(nivelPractica(r.dificultad))}</small></span>
            <span class="round-score">${r.correctas}/${r.total}</span></summary>
          <div class="round-history-body">${graficoRonda(r.correctas, r.total)}
            ${botonPdf(r.id)}</div></details>`).join('') || empty('Aún no tienes prácticas completadas.')}</div>
      </section>`;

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

function graficoRonda(correctas, total) {
  const incorrectas = total - correctas;
  return `<div class="round-chart">
    <div class="result-chart" role="img" aria-label="${correctas} aciertos y ${incorrectas} errores"
      style="--aciertos:${100 * correctas / total}%"><span>${correctas}<small>/${total}</small></span></div>
    <ul class="result-key"><li><i></i><strong>${correctas}</strong> Aciertos</li>
      <li><i></i><strong>${incorrectas}</strong> Errores</li></ul></div>`;
}

function botonPdf(id) {
  return button('Descargar solucionario PDF', `type="button" data-round-pdf="${id}"`);
}

async function descargarRonda(boton) {
  const id = boton.dataset.roundPdf;
  const blob = await api(`/alumno/tandas/${id}/solucionario.pdf`, { blob: true, protegido: true });
  if (!blob.type.includes('application/pdf') || !blob.size) throw new Error('No se recibió un solucionario válido.');
  const url = URL.createObjectURL(blob);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = `umbral-practica-${id}.pdf`;
  document.body.append(enlace);
  enlace.click();
  enlace.remove();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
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
    <div class="simulation-date">${icon('calendar')}<time datetime="${esc(fecha)}">${esc(fechaSimulacro.format(new Date(fecha)))}</time></div>
    <div class="simulation-body"><p class="eyebrow">${fecha >= fechaLima.format(new Date()) ? 'Próxima fecha' : 'Fecha pasada'}</p>
    <h2>${items.length} ${items.length === 1 ? 'simulacro programado' : 'simulacros programados'}</h2>
    <ul>${items.map(e => `<li>${esc(e.nombre)}</li>`).join('')}</ul></div>
    </article>`).join('') || empty('Aún no hay simulacros programados para tus cursos en estas fechas.');
}

function rutaCalendario(alumnoId, desde, hasta) {
  const ruta = account.rol === 'ALUMNO' ? '/alumno/simulacros' : `/apoderado/alumnos/${alumnoId}/simulacros`;
  return `${ruta}?${query({ desde, hasta })}`;
}

function tarjetasAsistencia(matriculas, registros) {
  const cursos = new Map(matriculas.map(c => [c.id, { nombre: c.nombre, clases: [] }]));
  for (const clase of registros) {
    if (!cursos.has(clase.cursoId)) cursos.set(clase.cursoId, { nombre: clase.curso, clases: [] });
    cursos.get(clase.cursoId).clases.push(clase);
  }
  if (!cursos.size) return empty('Aún no hay cursos con matrícula activa.');
  return [...cursos.values()].map(({ nombre, clases }) => {
    return `<details class="panel attendance-card"><summary><h2>${esc(nombre)}</h2><span aria-hidden="true">+</span></summary>
      <div class="attendance-content">${detalleAsistencia(clases)}</div></details>`;
  }).join('');
}

function detalleAsistencia(clases) {
  if (!clases.length) return '<p class="attendance-empty">Sin clases cerradas en los últimos 30 días.</p>';
  const presentes = clases.filter(c => c.presente).length;
  const porcentaje = Math.round(100 * presentes / clases.length);
  return `<div class="attendance-percent"><strong>${porcentaje}% de asistencia</strong><strong>${100 - porcentaje}% de inasistencia</strong></div>
    <div class="attendance-bar" role="img" aria-label="${porcentaje}% de asistencia, ${100 - porcentaje}% de inasistencia"><span style="width:${porcentaje}%"></span></div>
    <p class="muted">${presentes} presentes · ${clases.length - presentes} ausencias</p>
    <ul class="attendance-list">${clases.map(c => `<li><time datetime="${esc(c.fecha)}">${esc(fechaSimulacro.format(new Date(c.fecha.slice(0, 10))))}</time>
      <span class="attendance-state ${c.presente ? 'attended' : 'missed'}">${c.presente ? 'Presente' : 'Ausente'}</span></li>`).join('')}</ul>`;
}

async function cargarAsistencia(alumno) {
  const ruta = alumno ? `/apoderado/hijos/${alumno}` : '/alumno';
  const [cursos, registros] = await Promise.all([
    api(alumno ? `${ruta}/cursos` : '/alumno/tandas/cursos'), api(`${ruta}/asistencia/clases`),
  ]);
  return tarjetasAsistencia(cursos, registros);
}

async function asistencia() {
  const esApoderado = account.rol === 'APODERADO';
  if (!esApoderado && account.rol !== 'ALUMNO') return empty('Esta sección está disponible para alumnos y apoderados.');
  if (esApoderado && !account.hijos.length) return empty('No tienes alumnos vinculados.');
  const tarjetas = await cargarAsistencia(esApoderado ? account.hijos[0].id : null);
  return `<header class="section-banner">${icon('calendar')}<div><h1>Asistencia</h1><p>Clases cerradas durante los últimos 30 días.</p></div></header>
    ${esApoderado ? `<label class="panel attendance-selector">Alumno<select class="form-select" id="attendance-child">
      ${account.hijos.map(h => `<option value="${h.id}">${esc(h.nombre || h.email)}</option>`).join('')}</select></label>` : ''}
    <div class="attendance-grid" id="attendance-results" aria-live="polite">${tarjetas}</div>`;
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
  return `<header class="section-banner">${icon('calendar')}<div><h1>Simulacros</h1>
    <p>Explora las próximas fechas de tus cursos.</p></div></header><form id="calendar-search" class="panel filters">
    ${esAlumno ? '' : `<label>Alumno<select class="form-select" name="alumno">${hijos.map(h => `<option value="${h.id}">${esc(h.email)}</option>`).join('')}</select></label>`}
    ${field('Desde', 'desde', 'date', `required value="${desde}"`)}
    ${field('Hasta', 'hasta', 'date', `required value="${hasta}"`)}
    ${button('Consultar calendario')}</form><div class="simulation-grid" id="calendar-list" aria-live="polite">${eventosHtml(eventos)}</div>`;
}

function enunciadoHtml(texto, tema) {
  const bloques = texto.split(/\n\s*\n/);
  const pregunta = bloques.pop();
  const habilidad = tema === 'Comunicación' && bloques.length ? bloques.shift() : tema;
  return `<p class="eyebrow">${esc(habilidad)}</p>
    ${bloques.length ? `<blockquote class="practice-reading preserve">${esc(bloques.join('\n\n'))}</blockquote>` : ''}
    <h2 class="practice-prompt preserve">${esc(pregunta)}</h2>`;
}

/** Muestra solo la pregunta vigente; el servidor conserva el orden y confirma cada avance. */
const nivelPractica = valor => ({ FACIL: 'Fácil', INTERMEDIO: 'Intermedio', DIFICIL: 'Difícil' })[valor] ?? valor;

function mostrarPractica(panel, estado) {
  const p = estado.pregunta;
  if (!p) {
    panel.innerHTML = `<section class="panel exam-result"><div><h2>Resultados de la práctica</h2>
      <p>${esc(estado.curso)} · ${esc(nivelPractica(estado.dificultad))}
        · ${Math.floor((estado.segundosTranscurridos || 0) / 60)} min ${(estado.segundosTranscurridos || 0) % 60} s</p>
      <div class="actions">${botonPdf(estado.id)}
        <button class="btn btn-outline-secondary" type="button" id="new-practice">Iniciar otra práctica</button>
        <a class="btn btn-outline-secondary" href="#resultados">Ir al historial</a></div></div>
      ${graficoRonda(estado.correctas, 10)}</section>`;
    panel.querySelector('#new-practice').onclick = () => render();
    const descarga = panel.querySelector('[data-round-pdf]');
    descarga.onclick = () => perform(descarga, () => descargarRonda(descarga));
    return;
  }

  panel.innerHTML = `<section class="exam">
    <header class="exam-header">
      <div><p class="eyebrow">Práctica de admisión · ${esc(nivelPractica(estado.dificultad))}</p>
        <h2>${esc(estado.curso)}</h2></div>
      <div class="exam-clock"><span>${icon('calendar')} Tiempo sugerido</span>
        <output role="timer" aria-label="Tiempo de la práctica" aria-live="off"></output></div>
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
  iniciarCronometro(panel.querySelector('[role="timer"]'), estado.segundosTranscurridos);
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

function iniciarCronometro(reloj, segundosTranscurridos) {
  const inicio = performance.now() - 1000 * (segundosTranscurridos || 0);
  const actualizar = () => {
    const segundos = Math.ceil(minutosPractica * 60 - (performance.now() - inicio) / 1000);
    const minutos = Math.floor(Math.abs(segundos) / 60);
    const resto = Math.abs(segundos) % 60;
    reloj.textContent = `${segundos < 0 ? '+' : ''}${String(minutos).padStart(2, '0')}:${String(resto).padStart(2, '0')}`;
    reloj.classList.toggle('over-time', segundos < 0);
  };
  actualizar();
  const intervalo = setInterval(() => {
    if (reloj.isConnected) actualizar();
    else clearInterval(intervalo);
  }, 250);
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
    <section><h2>Clases abiertas <span class="status">${abiertas.length}</span></h2>
      ${abiertas.map(claseHtml).join('') || empty('No hay clases abiertas.')}
      <details class="mt-4"><summary>Clases cerradas (${cerradas.length})</summary>
        <div class="mt-3">${cerradas.map(claseHtml).join('') || empty('Todavía no hay clases cerradas.')}</div></details>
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

/** Solo ofrece hijos vinculados; el servidor vuelve a comprobar el vínculo en cada consulta. */
async function notificaciones() {
  if (account.rol !== 'APODERADO') return empty('Esta sección está disponible para apoderados.');
  const lists = await Promise.all(account.hijos.map(async h => ({ alumno: h, items: await api(`/apoderado/alumnos/${h.id}/notificaciones`) })));
  return `<p class="eyebrow">Seguimiento académico</p><h1>Notificaciones académicas</h1><p class="muted">Avisos sobre la asistencia de tus alumnos vinculados.</p>${lists.map(({ alumno, items }) => `<article class="panel"><h2>${esc(alumno.email)}</h2>${items.map(n => `<div class="question"><small class="muted">${esc(date(n.fecha))}</small><p class="preserve">${esc(n.descripcion)}</p></div>`).join('') || empty('No tienes notificaciones de este alumno.')}</article>`).join('') || empty('No tienes alumnos vinculados.')}`;
}

/** Conecta únicamente controles de la vista actual con sus operaciones reales. */
function bind(page) {
  const selectorAsistencia = document.querySelector('#attendance-child');
  if (selectorAsistencia) selectorAsistencia.onchange = () => perform(selectorAsistencia, async () => {
    const resultados = document.querySelector('#attendance-results');
    resultados.innerHTML = await cargarAsistencia(selectorAsistencia.value);
  });
  const form = (selector, callback) => document.querySelectorAll(selector).forEach(f => { f.onsubmit = event => { event.preventDefault(); if (!validar(f)) return; const values = Object.fromEntries(new FormData(f)); perform(event.submitter, () => callback(values, f)); }; });
  const click = (selector, callback) => document.querySelectorAll(selector).forEach(b => { b.onclick = () => perform(b, () => callback(b)); });
  click('[data-round-pdf]', descargarRonda);
  const agenda = document.querySelector('#schedule');
  if (agenda) bindHorario(agenda, hijo => api(horarioRuta(hijo)));
  const destacado = document.querySelector('#home-spotlight');
  if (destacado) bindInicioDestacado(destacado);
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
    await render();notice('La variante se guardó para revisión.',true);
  });
  form('#new-class', async values => { const s = account.secciones[Number(values.seccion)]; await api('/docente/clases', { method: 'POST', body: { seccionId: s.id, titulo: values.titulo, fin: values.fin + ':00' } }); await render(); notice('La clase fue programada.', true); });
  click('[data-close-class]', async b => { await api(`/docente/clases/${b.dataset.closeClass}/cerrar`, { method: 'PUT' }); await render(); notice('Asistencia cerrada. Los avisos están disponibles para los apoderados vinculados.', true); });
  click('[data-class-students]', async b => {
    const alumnos = await api(`/docente/clases/${b.dataset.classStudents}/alumnos`);
    document.querySelector(`#class-${b.dataset.classStudents}`).innerHTML = alumnos.map(a => `<div class="d-flex justify-content-between align-items-center question"><span>${esc([a.first_name, a.last_name].filter(Boolean).join(' ') || a.email)}</span>${a.presente ? badge('PRESENTE') : b.dataset.classClosed === 'true' ? badge('SIN ASISTENCIA') : `<button class="btn btn-outline-secondary" data-presente="${a.id}" data-class-id="${b.dataset.classStudents}">Registrar presente</button>`}</div>`).join('') || empty('No hay alumnos matriculados.');
    bind('attendance-list');
  });
  click('[data-presente]', async b => { await api(`/docente/clases/${b.dataset.classId}/presentes/${b.dataset.presente}`, { method: 'PUT' }); b.outerHTML = badge('PRESENTE'); });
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
    document.querySelector('.practice-intro')?.remove();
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
  form('#new-doubt', async values => { const s = account.secciones[Number(values.seccion)]; await api('/alumno/dudas', { method: 'POST', body: { docenteId: s.docente_id, seccionId: s.id, tema: values.tema, texto: values.texto } }); await render(); notice('Tu consulta fue registrada.', true); });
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
  click('[data-resolve]', async b => { await api(`${prefix}/dudas/${b.dataset.resolve}/resolver`, { method: 'PUT' }); await render(); notice('La consulta quedó resuelta.', true); });
  form('[data-group-response]', async (values, f) => { await api(`/docente/dudas/grupos/${f.dataset.groupResponse}/respuestas`, { method: 'POST', body: values }); await render(); notice('La respuesta se guardó para las consultas del grupo.', true); });
  click('[data-group-history]', async b => { const responses = await api(`/docente/dudas/grupos/${b.dataset.groupHistory}/respuestas`); document.querySelector(`#group-history-${b.dataset.groupHistory}`).textContent = responses.map(r => `${date(r.fecha)}\n${r.texto}`).join('\n\n') || 'Todavía no hay respuestas.'; });
  form('#bank-search', async values => { const qs = await api(`/docente/preguntas?${query({ ...values, docenteId: account.id })}`); document.querySelector('#bank-list').innerHTML = bankHtml(qs); bind('bank-list'); });
  form('[data-question]', async (v, f) => {
    const opciones = v.opciones.split('\n').map(o => o.trim()).filter(Boolean);
    if (opciones.length < 2 || !opciones.includes(v.respuestaCorrecta)) throw new Error('Introduce al menos dos opciones y una respuesta correcta que coincida con una opción.');
    await api(`/docente/preguntas/${f.dataset.question}/aprobar`, { method: 'PUT', body: { ...v, opciones } }); await render(); notice('Pregunta guardada y aprobada.', true);
  });
  form('[data-reject]', async (values, f) => { await api(`/docente/preguntas/${f.dataset.reject}/rechazar`, { method: 'PUT', body: values }); await render(); notice('Pregunta rechazada.', true); });
  click('[data-solution]', async b => { const s = await api(`/docente/preguntas/${b.dataset.solution}/solucionario`, { method: 'POST' }); document.querySelector(`#solution-${b.dataset.solution}`).textContent = `Solucionario ${s.id} · ${s.estado}\n${s.pasoAPaso}`; });
  click('[data-review-solution]', async b => {
    const s = await api(`/docente/preguntas/${b.dataset.reviewSolution}/solucionario`);
    document.querySelector(`#solution-${b.dataset.reviewSolution}`).innerHTML = `<p>${esc(s.estado)}</p><p class="preserve">${esc(s.pasoAPaso)}</p>${s.estado === 'BORRADOR' ? button('Aprobar solucionario revisado', `data-approve-solution="${s.id}"`) : ''}`;
    bind('solution-review');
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
  const [path]=location.hash.slice(1).split('?');
  if(account && account.rol!=='VISITANTE'){render();return;}
  if(path==='practicas'){account={rol:'VISITANTE',email:'Catálogo público',secciones:[],hijos:[]};render();}
  else if(['acceso','cursos','asistencia','consultas','resultados','calendario','cuenta','dudas','sesion','reportes','horario'].includes(path)){login();}
  else if(path==='herramientas'){if(!document.querySelector('#herramientas'))publicHome(); document.querySelector('#herramientas')?.scrollIntoView({behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'});}
  else publicHome();
}
async function cargarCuenta() {
  const perfil = await api('/cuenta');
  if (!['ALUMNO', 'DOCENTE'].includes(perfil.rol)) {
    throw new Error('Este acceso es para alumnos y docentes. Usa Gestión y familias.');
  }
  account = perfil;
  aplicarTema(account.perfil?.tema_campus);
  practicaActiva = null;
}

async function start() { await cargarCuenta(); await render(); }
window.addEventListener('hashchange', navigate);
window.addEventListener('session-expired', login);
if (session.get()) start().catch(error => { login(); notice(error.message); }); else navigate();
