import { esc } from './api.js';

const dias = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'];
const diaEnLima = new Intl.DateTimeFormat('es-PE', { weekday: 'long', timeZone: 'America/Lima' });
const intervalo = 40;
const minutos = hora => Number(hora.slice(0, 2)) * 60 + Number(hora.slice(3, 5));
const etiquetaHora = minuto => [Math.floor(minuto / 60), minuto % 60]
  .map(numero => String(numero).padStart(2, '0')).join(':');

// Las clases que se cruzan usan carriles paralelos dentro de la columna del día.
export function distribuirClases(clases) {
  const ordenadas = clases.map(clase => ({
    ...clase, inicio: minutos(clase.horaInicio), fin: minutos(clase.horaFin),
  })).sort((a, b) => a.inicio - b.inicio || b.fin - a.fin);
  let grupo = [];
  let carriles = [];
  const resultado = [];

  for (const clase of ordenadas) {
    if (carriles.every(fin => fin <= clase.inicio)) {
      resultado.push(...grupo.map(bloque => ({ ...bloque, ancho: carriles.length })));
      grupo = [];
      carriles = [];
    }
    let carril = carriles.findIndex(fin => fin <= clase.inicio);
    if (carril === -1) carril = carriles.length;
    carriles[carril] = clase.fin;
    grupo.push({ ...clase, carril });
  }
  return resultado.concat(grupo.map(bloque => ({ ...bloque, ancho: carriles.length })));
}

function bloque(clase, dia, tono, desde) {
  const horario = `${clase.horaInicio} – ${clase.horaFin}`;
  const datos = { curso: clase.curso, dia, horario, docente: clase.docente,
    seccion: clase.seccion, aula: clase.aula, sede: clase.sede };
  return `<div class="week-slot"
    style="--inicio:${(clase.inicio - desde) / intervalo};--duracion:${(clase.fin - clase.inicio) / intervalo};--carril:${clase.carril};--carriles:${clase.ancho}">
    <button type="button" class="week-class week-tone-${tono}"
    ${Object.entries(datos).map(([campo, valor]) => `data-${campo}="${esc(valor)}"`).join(' ')}
    aria-label="${esc(`${clase.curso}, ${dia}, ${horario}, docente ${clase.docente}, sección ${clase.seccion}`)}"
    aria-haspopup="dialog">
    <span class="week-class-time">${esc(horario)}</span><strong>${esc(clase.curso)}</strong>
    <small>${esc(clase.aula)}</small>
  </button></div>`;
}

export function semana(clases) {
  const hoy = diaEnLima.format(new Date()).toLowerCase();
  const desde = Math.floor(Math.min(480, ...clases.map(clase => minutos(clase.horaInicio))) / intervalo) * intervalo;
  const hasta = Math.ceil(Math.max(1360, ...clases.map(clase => minutos(clase.horaFin))) / intervalo) * intervalo;
  const filas = (hasta - desde) / intervalo;
  const tonos = new Map([...new Set(clases.map(clase => clase.curso))].sort()
    .map((curso, indice) => [curso, indice % 10]));
  return `${clases.length ? '' : '<p class="empty">Aún no hay clases programadas.</p>'}
    ${tonos.size ? `<ul class="schedule-legend" aria-label="Colores de los cursos">${[...tonos].map(([curso, tono]) =>
      `<li class="week-tone-${tono}">${esc(curso)}</li>`).join('')}</ul>` : ''}
    <div class="week-scroll" role="region" aria-label="Horario semanal de lunes a domingo" tabindex="0">
      <div class="week-grid" style="--filas:${filas}">
        <div class="week-clock"><div class="week-day">Hora</div>
          <div class="week-times" aria-hidden="true">${Array.from({ length: filas }, (_, i) =>
            `<span>${etiquetaHora(desde + i * intervalo)}</span>`).join('')}</div>
        </div>
        ${dias.map((dia, i) => `<section class="week-column" aria-label="${dia}">
          <h3 class="week-day" ${dia.toLowerCase() === hoy ? 'aria-current="date"' : ''}>${dia}</h3>
          <div class="week-day-items">${distribuirClases(clases.filter(clase => clase.dia === i + 1))
            .map(clase => bloque(clase, dia, tonos.get(clase.curso), desde)).join('')}</div>
        </section>`).join('')}
      </div>
    </div>`;
}

export function bindHorario(agenda, cargarClases) {
  const tabla = agenda.querySelector('#schedule-list');
  const vistazo = agenda.querySelector('#class-preview');
  const detalle = agenda.querySelector('#class-details');
  const selector = agenda.querySelector('#schedule-child');
  let activo;
  let solicitud = 0;

  function completar(panel, datos) {
    for (const campo of panel.querySelectorAll('[data-detail]')) {
      campo.textContent = datos[campo.dataset.detail] || 'Sin registrar';
    }
  }

  function ocultar() {
    activo = undefined;
    vistazo.hidden = true;
  }

  tabla.onpointerover = event => {
    const slot = event.target.closest('.week-slot');
    if (event.pointerType !== 'mouse' || !slot || activo === slot) return;
    activo = slot;
    const clase = slot.querySelector('.week-class');
    completar(vistazo, clase.dataset);
    vistazo.hidden = false;
    const ancla = slot.getBoundingClientRect();
    const { width, height } = vistazo.getBoundingClientRect();
    const x = Math.max(8, Math.min(ancla.left, document.documentElement.clientWidth - width - 8));
    const y = ancla.bottom + height + 16 <= window.innerHeight
      ? ancla.bottom + 6 : Math.max(8, ancla.top - height - 6);
    vistazo.style.left = `${x}px`;
    vistazo.style.top = `${y}px`;
  };

  tabla.onpointerout = event => {
    if (activo?.contains(event.target) && !activo.contains(event.relatedTarget)) ocultar();
  };

  tabla.onclick = event => {
    const clase = event.target.closest('.week-slot')?.querySelector('.week-class');
    if (!clase) return;
    ocultar();
    completar(detalle, clase.dataset);
    detalle.showModal();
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
