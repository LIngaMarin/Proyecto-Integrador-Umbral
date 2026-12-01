import { esc } from './api.js';
import { icon } from './icons.js';

const imagenes = ['estudio', 'aula', 'estudiantes'];

export function catalogoCursos(cursos, rol) {
  return `<header class="section-banner">${icon('book')}<div><h1>Cursos</h1><p>${rol === 'ALUMNO'
    ? 'Tus cursos matriculados y sus prácticas.' : 'Cursos asignados a tus secciones.'}</p></div></header>
    ${cursos.length ? `<div class="course-grid">${cursos.map((curso, i) => {
      const destino = rol === 'ALUMNO' ? `#practicas?curso=${encodeURIComponent(curso.id)}` : '#horario';
      return `<details class="course-card week-tone-${i % 10}">
        <summary><span class="course-image"><img src="/images/${imagenes[i % imagenes.length]}.webp" alt="" loading="lazy"></span>
        <span class="course-copy"><strong>${esc(curso.nombre)}</strong><span aria-hidden="true">+</span></span></summary>
        <div class="course-details">
        ${curso.secciones.map(s => `<dl><dt>Sección</dt><dd>${esc(s.nombre)}</dd>
          <dt>${s.docentes.length === 1 ? 'Docente' : 'Docentes'}</dt><dd>${esc(s.docentes.join(', ') || 'Por asignar')}</dd></dl>`).join('')}
        <a href="${destino}" aria-label="${rol === 'ALUMNO' ? 'Practicar' : 'Ver horario de'} ${esc(curso.nombre)}">
          ${rol === 'ALUMNO' ? 'Ir a practicar' : 'Ver horario'} ${icon('arrow')}</a></div>
      </details>`;
    }).join('')}</div>` : '<p class="empty">Todavía no tienes cursos asignados.</p>'}`;
}
