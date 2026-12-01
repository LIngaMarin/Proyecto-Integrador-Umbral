import { esc } from './api.js';
import { icon } from './icons.js';

const imagenes = ['estudio', 'aula', 'estudiantes'];

export function catalogoCursos(cursos, rol) {
  return `<header class="section-banner">${icon('book')}<div><h1>Cursos</h1><p>${rol === 'ALUMNO'
    ? 'Tus cursos matriculados y sus prácticas.' : 'Cursos asignados a tus secciones.'}</p></div></header>
    ${cursos.length ? `<div class="course-grid">${cursos.map((curso, i) => {
      const destino = rol === 'ALUMNO' ? `#practicas?curso=${encodeURIComponent(curso.id)}` : '#horario';
      return `<article class="course-card week-tone-${i % 10}">
        <div class="course-image"><img src="/images/${imagenes[i % imagenes.length]}.webp" alt="" loading="lazy"></div>
        <div class="course-copy"><h2>${esc(curso.nombre)}</h2>
        <a href="${destino}" aria-label="${rol === 'ALUMNO' ? 'Practicar' : 'Ver horario de'} ${esc(curso.nombre)}">
          ${rol === 'ALUMNO' ? 'Practicar' : 'Ver horario'} ${icon('arrow')}</a></div>
      </article>`;
    }).join('')}</div>` : '<p class="empty">Todavía no tienes cursos asignados.</p>'}`;
}
