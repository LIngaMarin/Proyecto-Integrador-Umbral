import { icon } from './icons.js';

const paneles = [
  { titulo: 'Pon a prueba lo que sabes', texto: 'Elige un curso y practica a tu ritmo.',
    accion: 'Ir a prácticas', ruta: 'practicas', imagen: 'estudio.webp' },
  { titulo: 'Organiza tu semana', texto: 'Encuentra el horario, el aula y el docente de cada clase.',
    accion: 'Ver mi horario', ruta: 'horario', imagen: 'aula.webp' },
  { titulo: 'Prepárate para tu próximo simulacro', texto: 'Revisa las fechas y reserva tiempo para practicar.',
    accion: 'Ver simulacros', ruta: 'calendario', imagen: 'estudiantes.webp' },
];

export function inicioAlumno() {
  return `<section id="student-spotlight" class="student-spotlight" aria-label="Accesos destacados">
    ${paneles.map(({ titulo, texto, accion, ruta, imagen }, i) => `<article class="spotlight-slide" ${i ? 'hidden' : ''}>
      <img src="/images/${imagen}" alt="" width="1280" height="740" ${i ? 'loading="lazy"' : 'fetchpriority="high"'}>
      <div class="spotlight-copy"><h2>${titulo}</h2><p>${texto}</p>
        <div class="actions"><a class="btn btn-primary" href="#${ruta}">${accion} ${icon('arrow')}</a>
          ${i === 0 ? '<a class="btn btn-outline-light" href="#horario">Ver mi horario</a>' : ''}
        </div></div>
    </article>`).join('')}
    <div class="spotlight-controls">
      <button type="button" data-slide="-1" aria-label="Panel anterior">‹</button>
      <output aria-live="polite">1 de ${paneles.length}</output>
      <button type="button" data-slide="1" aria-label="Panel siguiente">›</button>
    </div>
  </section>`;
}

export function bindInicioAlumno(panel) {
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
