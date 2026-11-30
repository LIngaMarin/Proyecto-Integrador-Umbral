import { esc } from './api.js';

const dias = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'];
const diaEnLima = new Intl.DateTimeFormat('es-PE', { weekday: 'long', timeZone: 'America/Lima' });

export function semana(clases) {
  if (!clases.length) return '<p class="empty">Aún no hay clases programadas.</p>';
  const hoy = diaEnLima.format(new Date()).toLowerCase();
  const horas = [...new Set(clases.map(clase => clase.horaInicio))].sort();
  const tonos = new Map([...new Set(clases.map(clase => clase.curso))].sort()
    .map((curso, i) => [curso, i % 5]));
  const diasVisibles = clases.some(clase => clase.dia === 7) ? dias : dias.slice(0, 6);
  const celdas = new Map();
  for (const clase of clases) {
    const clave = `${clase.horaInicio}/${clase.dia}`;
    if (!celdas.has(clave)) celdas.set(clave, []);
    celdas.get(clave).push(clase);
  }
  return `<div class="week-scroll" role="region" aria-label="Cuadrícula semanal" tabindex="0">
    <table class="week-grid"><thead><tr><th scope="col">Hora</th>
    ${diasVisibles.map(dia => `<th scope="col" ${dia.toLowerCase() === hoy ? 'aria-current="date"' : ''}>${dia}</th>`).join('')}
    </tr></thead><tbody>${horas.map(hora => `<tr><th scope="row">${esc(hora)}</th>
      ${diasVisibles.map((_, i) => `<td>${(celdas.get(`${hora}/${i + 1}`) || []).map(clase => {
        const horaClase = `${clase.horaInicio} – ${clase.horaFin}`;
        const lugar = [clase.aula, clase.sede].filter(Boolean).join(' · ');
        return `<button type="button" class="week-class week-tone-${tonos.get(clase.curso)}"
          data-curso="${esc(clase.curso)}" data-hora="${esc(horaClase)}" data-docente="${esc(clase.docente)}"
          data-seccion="${esc(clase.seccion)}" data-lugar="${esc(lugar)}"
          aria-label="${esc(`${clase.curso}, ${dias[i]}, ${horaClase}, docente ${clase.docente}, sección ${clase.seccion}`)}"
          aria-controls="class-details" aria-expanded="false">
            <strong>${esc(clase.curso)}</strong><span>${esc(horaClase)}</span>
          </button>`;
      }).join('')}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
}

export function bindHorario(agenda, cargarClases) {
  const tabla = agenda.querySelector('#schedule-list');
  const detalles = agenda.querySelector('#class-details');
  const selector = agenda.querySelector('#schedule-child');
  let seleccionado;
  let solicitud = 0;

  function ocultar() {
    seleccionado?.setAttribute('aria-expanded', 'false');
    seleccionado = undefined;
    detalles.hidden = true;
  }

  function mostrar(clase) {
    if (seleccionado === clase) return;
    ocultar();
    seleccionado = clase;
    for (const campo of ['curso', 'hora', 'docente', 'seccion', 'lugar']) {
      detalles.querySelector(`[data-detail="${campo}"]`).textContent = clase.dataset[campo];
    }
    clase.setAttribute('aria-expanded', 'true');
    detalles.hidden = false;
    const ancla = clase.getBoundingClientRect();
    const { width, height } = detalles.getBoundingClientRect();
    const x = Math.max(8, Math.min(ancla.left, document.documentElement.clientWidth - width - 8));
    const y = ancla.bottom + height + 16 <= window.innerHeight
      ? ancla.bottom + 8 : Math.max(8, ancla.top - height - 8);
    detalles.style.left = `${x}px`;
    detalles.style.top = `${y}px`;
  }

  tabla.onpointerover = event => {
    const clase = event.target.closest('.week-class');
    if (clase && event.pointerType === 'mouse') mostrar(clase);
  };
  tabla.onpointerout = event => {
    if (event.pointerType === 'mouse' && seleccionado?.contains(event.target)
        && !seleccionado.contains(event.relatedTarget) && document.activeElement !== seleccionado) ocultar();
  };
  tabla.onfocusin = event => {
    const clase = event.target.closest('.week-class');
    if (clase?.matches(':focus-visible')) mostrar(clase);
  };
  tabla.onfocusout = ocultar;
  tabla.onclick = event => {
    const clase = event.target.closest('.week-class');
    if (clase) mostrar(clase);
    else ocultar();
  };
  agenda.onkeydown = event => {
    if (event.key === 'Escape') ocultar();
  };
  agenda.addEventListener('scroll', ocultar, { capture: true });
  if (selector) selector.onchange = async () => {
    const actual = ++solicitud;
    ocultar();
    tabla.innerHTML = '<p role="status">Cargando horario…</p>';
    try {
      const clases = await cargarClases(selector.value);
      if (agenda.isConnected && actual === solicitud) tabla.innerHTML = semana(clases);
    } catch (error) {
      if (agenda.isConnected && actual === solicitud) {
        tabla.innerHTML = `<p class="empty" role="alert">${esc(error.message)}</p>`;
      }
    }
  };
}
