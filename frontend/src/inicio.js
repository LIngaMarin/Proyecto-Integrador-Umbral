import { icon } from './icons.js';

const panelesPorRol = {
  ALUMNO: [
    { titulo: 'Pon a prueba lo que sabes', texto: 'Elige un curso y practica a tu ritmo.',
      accion: 'Ir a prácticas', ruta: 'practicas', imagen: 'estudio.webp' },
    { titulo: 'Organiza tu semana', texto: 'Encuentra el horario, el aula y el docente de cada clase.',
      accion: 'Ver mi horario', ruta: 'horario', imagen: 'aula.webp' },
    { titulo: 'Prepárate para tu próximo simulacro', texto: 'Revisa las fechas y reserva tiempo para practicar.',
      accion: 'Ver simulacros', ruta: 'calendario', imagen: 'estudiantes.webp' },
  ],
  DOCENTE: [
    { titulo: 'Acompaña a tus estudiantes', texto: 'Revisa y responde las consultas de tus secciones.',
      accion: 'Atender consultas', ruta: 'consultas', imagen: 'estudiantes.webp' },
    { titulo: 'Organiza tus clases', texto: 'Consulta los horarios, aulas y secciones que tienes asignados.',
      accion: 'Ver mi horario', ruta: 'horario', imagen: 'aula.webp' },
    { titulo: 'Sigue el avance de tus secciones', texto: 'Revisa sus resultados y descarga los informes académicos.',
      accion: 'Ver reportes', ruta: 'reportes', imagen: 'estudio.webp' },
  ],
  APODERADO: [
    { titulo: 'Acompaña su preparación', texto: 'Consulta los próximos simulacros de tus alumnos vinculados.',
      accion: 'Ver calendario', ruta: 'calendario', imagen: 'estudiantes.webp' },
    { titulo: 'Revisa su semana de clases', texto: 'Consulta los horarios, aulas y docentes de cada alumno.',
      accion: 'Ver el horario', ruta: 'horario', imagen: 'aula.webp' },
    { titulo: 'Mantente al día', texto: 'Revisa las novedades de asistencia en el Campus.',
      accion: 'Ver notificaciones', ruta: 'notificaciones', imagen: 'estudio.webp' },
  ],
};

export function inicioDestacado(rol) {
  const paneles = panelesPorRol[rol];
  if (!paneles) return '';
  const accionHorario = paneles.find(panel => panel.ruta === 'horario').accion;
  return `<section id="home-spotlight" class="home-spotlight" aria-label="Accesos destacados">
    ${paneles.map(({ titulo, texto, accion, ruta, imagen }, i) => `<article class="spotlight-slide" ${i ? 'hidden' : ''}>
      <img src="/images/${imagen}" alt="" width="1280" height="740" ${i ? 'loading="lazy"' : 'fetchpriority="high"'}>
      <div class="spotlight-copy"><h2>${titulo}</h2><p>${texto}</p>
        <div class="actions"><a class="btn btn-primary" href="#${ruta}">${accion} ${icon('arrow')}</a>
          ${i === 0 ? `<a class="btn btn-outline-light" href="#horario">${accionHorario}</a>` : ''}
        </div></div>
    </article>`).join('')}
    <div class="spotlight-controls">
      <button type="button" data-slide="-1" aria-label="Panel anterior">‹</button>
      <output aria-live="polite">1 de ${paneles.length}</output>
      <button type="button" data-slide="1" aria-label="Panel siguiente">›</button>
    </div>
  </section>`;
}

export function bindInicioDestacado(panel) {
  const slides = [...panel.querySelectorAll('.spotlight-slide')];
  const estado = panel.querySelector('output');
  let actual = 0;
  panel.querySelectorAll('[data-slide]').forEach(boton => {
    boton.onclick = () => {
      slides[actual].hidden = true;
      actual = (actual + Number(boton.dataset.slide) + slides.length) % slides.length;
      slides[actual].hidden = false;
      estado.textContent = `${actual + 1} de ${slides.length}`;
    };
  });
}
