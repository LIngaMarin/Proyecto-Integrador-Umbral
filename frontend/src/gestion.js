import { api, esc, query, session } from './api.js';

// HU 23, 24, 26, 29, 39 y 42: herramientas del docente que usan las rutas nuevas de Spring.
const vacio = m => `<div class="empty">${esc(m)}</div>`;
const fecha = v => v ? new Date(/[zZ]$|[+-]\d{2}:\d{2}$/.test(String(v)) ? v : `${v}-05:00`).toLocaleString('es-PE', { timeZone: 'America/Lima' }) : '';
const seccionesHtml = account => account.secciones.map(s => `<option value="${s.id}">${esc(s.curso || '')} · ${esc(s.nombre)}</option>`).join('');
const estado = e => `<span class="status ${e === 'PENDIENTE' ? 'pending' : ''}">${esc(e)}</span>`;

function historialHtml(filas) {
  if (!filas.length) return vacio('No hay decisiones con estos filtros.');
  return `<div class="table-wrap"><table class="table align-middle"><thead><tr><th>Fecha</th><th>Decisión</th><th>Tema</th><th>Pregunta</th><th>Motivo</th></tr></thead><tbody>${filas.map(h => `<tr><td>${esc(fecha(h.fecha))}</td><td>${estado(h.decision)}</td><td>${esc(h.tema)}</td><td>${esc(h.enunciado)}</td><td>${esc(h.motivo || '—')}</td></tr>`).join('')}</tbody></table></div>`;
}

function resultadosHtml(filas) {
  if (!filas.length) return vacio('Todavía no hay resultados importados para este simulacro.');
  return `<div class="table-wrap"><table class="table align-middle"><thead><tr><th>Alumno</th><th>Puntaje (0–20)</th><th>Temas incorrectos (separados por ;)</th><th></th></tr></thead><tbody>${filas.map(r => `<tr><td>Alumno #${esc(r.alumnoId)}</td><td><input class="form-control" type="number" min="0" max="20" step="0.01" value="${esc(r.puntaje)}" data-puntaje="${r.id}"></td><td><input class="form-control" value="${esc(r.temasIncorrectos.join('; '))}" data-temas="${r.id}"></td><td><button class="btn btn-outline-secondary" data-corregir="${r.id}">Corregir</button></td></tr>`).join('')}</tbody></table></div>`;
}

function recordatoriosHtml(filas) {
  if (!filas.length) return vacio('No has programado recordatorios.');
  return filas.map(r => `<div class="question d-flex justify-content-between gap-2"><div><small class="muted">${esc(fecha(r.enviarEn))} · sección ${esc(r.seccionId)}</small><p class="preserve mb-1">${esc(r.mensaje)}</p>${estado(r.estado)}${r.enviados ? ` <small class="muted">${r.enviados} correos</small>` : ''}</div>${r.estado === 'PENDIENTE' ? `<button class="btn btn-outline-danger btn-sm" data-cancelar="${r.id}">Cancelar</button>` : ''}</div>`).join('');
}

/** Vista "Gestión académica" del docente. */
export async function gestion(account) {
  if (account.rol !== 'DOCENTE') return vacio('Esta sección está disponible para docentes.');
  const [historial, recordatorios, preguntas, proxima] = await Promise.all([
    api(`/docente/preguntas/historial?${query({ docenteId: account.id })}`),
    api('/docente/recordatorios'),
    api(`/docente/preguntas?${query({ docenteId: account.id })}`),
    api('/docente/proxima-clase').catch(() => null),
  ]);
  const aprobadas = preguntas.filter(p => p.estado === 'APROBADA');
  const sinSecciones = !account.secciones.length;
  return `<p class="eyebrow">Docente</p><h1>Gestión académica</h1><p class="muted">Historial del banco, resultados de simulacros, errores frecuentes y recordatorios.</p>
  ${proxima ? `<article class="panel"><h2>Próxima clase</h2><p class="mb-0"><strong>${esc(proxima.curso)}</strong> · Sección ${esc(proxima.seccion)} · ${esc(proxima.fecha)} de ${esc(proxima.horaInicio)} a ${esc(proxima.horaFin)} · Aula ${esc(proxima.aula)}, ${esc(proxima.sede)}</p><small class="muted">Te llegará un correo 30 minutos antes.</small></article>` : ''}
  <article class="panel"><h2>Historial de preguntas aprobadas y rechazadas</h2>
    <form id="hist-filtros" class="filters"><label>Decisión<select class="form-select" name="decision"><option value="">Todas</option><option>APROBADA</option><option>RECHAZADA</option></select></label><label>Tema<input class="form-control" name="tema"></label><label>Desde<input class="form-control" type="date" name="desde"></label><label>Hasta<input class="form-control" type="date" name="hasta"></label><button class="btn btn-outline-secondary">Filtrar</button></form>
    <div id="hist-lista" class="mt-3">${historialHtml(historial)}</div></article>
  <article class="panel"><h2>Resultados de simulacro</h2>${sinSecciones ? vacio('No tienes secciones asignadas.') : `
    <p class="muted">Descarga la plantilla, llénala (alumno_id, puntaje de 0 a 20, temas incorrectos separados por ;) y súbela. Las filas con error se informan sin perder las correctas.</p>
    <form id="res-form" class="filters"><label>Sección<select class="form-select" name="seccion">${seccionesHtml(account)}</select></label><label>Simulacro<select class="form-select" name="simulacro"></select></label><label>Archivo CSV<input class="form-control" type="file" name="file" accept=".csv,text/csv"></label><button class="btn btn-primary" name="importar">Importar</button><button type="button" class="btn btn-outline-secondary" id="res-plantilla">Descargar plantilla</button><button type="button" class="btn btn-outline-secondary" id="res-ver">Ver resultados</button></form>
    <div id="res-estado" class="mt-3" role="status" aria-live="polite"></div><div id="res-lista"></div>`}</article>
  <article class="panel"><h2>Errores comunes de una pregunta</h2>${aprobadas.length ? `
    <form id="err-form" class="filters"><label class="flex-grow-1">Pregunta aprobada<select class="form-select" name="pregunta">${aprobadas.map(p => `<option value="${p.id}">${esc(p.tema)} · ${esc(p.enunciado.slice(0, 80))}</option>`).join('')}</select></label><button class="btn btn-outline-secondary">Explicar errores</button></form>
    <div id="err-salida" class="mt-3"></div>` : vacio('Aprueba preguntas para analizar sus errores.')}</article>
  <article class="panel"><h2>Recordatorios de simulacro</h2>${sinSecciones ? vacio('No tienes secciones asignadas.') : `
    <form id="rec-form" class="filters"><label>Sección<select class="form-select" name="seccion">${seccionesHtml(account)}</select></label><label>Enviar el<input class="form-control" type="datetime-local" name="enviarEn" required></label><label class="flex-grow-1">Mensaje<input class="form-control" name="mensaje" maxlength="500" required placeholder="Mañana es el simulacro: trae DNI y lápiz"></label><button class="btn btn-primary">Programar</button></form>`}
    <div id="rec-lista" class="mt-3">${recordatoriosHtml(recordatorios)}</div></article>`;
}

/** Conecta los formularios de la vista; cada acción vuelve a consultar al backend. */
export function bindGestion(account) {
  const aviso = (texto, ok = false) => {
    const n = document.querySelector('#notice');
    if (n) n.innerHTML = `<div class="alert alert-${ok ? 'success' : 'danger'}" role="${ok ? 'status' : 'alert'}">${esc(texto)}</div>`;
  };
  const ocupado = async (boton, accion) => {
    if (boton) boton.disabled = true;
    try { await accion(); } catch (e) { aviso(e.message); } finally { if (boton) boton.disabled = false; }
  };

  const hist = document.querySelector('#hist-filtros');
  if (hist) hist.onsubmit = e => {
    e.preventDefault();
    const v = Object.fromEntries(new FormData(hist));
    ocupado(e.submitter, async () => {
      document.querySelector('#hist-lista').innerHTML = historialHtml(await api(`/docente/preguntas/historial?${query({ docenteId: account.id, ...v })}`));
    });
  };

  const res = document.querySelector('#res-form');
  if (res) {
    const estadoRes = document.querySelector('#res-estado');
    const lista = document.querySelector('#res-lista');
    const cargarSimulacros = async () => {
      const datos = await api(`/docente/secciones/${res.elements.seccion.value}/rendimiento`);
      res.elements.simulacro.innerHTML = datos.simulacros.map(s => `<option value="${s.id}">${esc(s.nombre || `Simulacro #${s.id}`)}${s.fecha ? ` · ${esc(s.fecha)}` : ''}</option>`).join('');
    };
    const ruta = () => `/docente/secciones/${res.elements.seccion.value}/simulacros/${res.elements.simulacro.value}/resultados`;
    const verResultados = async () => {
      if (!res.elements.simulacro.value) { lista.innerHTML = vacio('La sección no tiene simulacros programados.'); return; }
      lista.innerHTML = resultadosHtml(await api(ruta()));
      lista.querySelectorAll('[data-corregir]').forEach(b => {
        b.onclick = () => ocupado(b, async () => {
          const id = b.dataset.corregir;
          const temas = lista.querySelector(`[data-temas="${id}"]`).value.split(';').map(t => t.trim()).filter(Boolean);
          const r = await api(`/docente/resultados/${id}`, { method: 'PUT', body: { puntaje: Number(lista.querySelector(`[data-puntaje="${id}"]`).value), temasIncorrectos: temas } });
          aviso(`Resultado corregido. Temas débiles de la sección: ${r.temasDebiles.map(t => `${t.tema} (${t.cantidadErrores})`).join(', ') || 'ninguno'}`, true);
        });
      });
    };
    res.elements.seccion.onchange = () => ocupado(null, async () => { await cargarSimulacros(); await verResultados(); });
    res.elements.simulacro.onchange = () => ocupado(null, verResultados);
    document.querySelector('#res-ver').onclick = e => ocupado(e.currentTarget, verResultados);
    document.querySelector('#res-plantilla').onclick = e => ocupado(e.currentTarget, async () => {
      const r = await fetch('/api/docente/resultados/plantilla', { headers: { Authorization: `Bearer ${session.get()}` } });
      if (!r.ok) throw new Error('No se pudo descargar la plantilla.');
      const enlace = Object.assign(document.createElement('a'), { href: URL.createObjectURL(await r.blob()), download: 'plantilla_resultados.csv' });
      enlace.click();
      URL.revokeObjectURL(enlace.href);
    });
    res.onsubmit = e => {
      e.preventDefault();
      const archivo = res.elements.file.files[0];
      if (!archivo) { aviso('Elige el archivo CSV con los resultados.'); return; }
      const datos = new FormData();
      datos.append('file', archivo);
      ocupado(e.submitter, async () => {
        const r = await api(ruta(), { method: 'POST', body: datos });
        estadoRes.innerHTML = `<p><strong>${r.importados}</strong> nuevos · <strong>${r.actualizados}</strong> actualizados · <strong>${r.errores.length}</strong> filas con error</p>${r.errores.length ? `<ul class="text-danger">${r.errores.map(x => `<li>Fila ${x.fila}: ${esc(x.mensaje)}</li>`).join('')}</ul>` : ''}`;
        await verResultados();
      });
    };
    ocupado(null, async () => { await cargarSimulacros(); await verResultados(); });
  }

  const err = document.querySelector('#err-form');
  if (err) err.onsubmit = e => {
    e.preventDefault();
    ocupado(e.submitter, async () => {
      const r = await api(`/docente/preguntas/${err.elements.pregunta.value}/errores-comunes`);
      document.querySelector('#err-salida').innerHTML = `<p class="muted">${r.intentos} primeros intentos · ${r.incorrectas} incorrectos${r.generadoPorIA ? ' · explicación generada con IA' : ''}</p>${r.errores.length ? `<ul>${r.errores.map(x => `<li>"${esc(x.respuesta)}": ${x.cantidad} alumnos (${x.porcentaje}%)</li>`).join('')}</ul>` : ''}<p class="preserve">${esc(r.explicacion)}</p>`;
    });
  };

  const rec = document.querySelector('#rec-form');
  const recLista = document.querySelector('#rec-lista');
  const enlazarCancelar = () => recLista.querySelectorAll('[data-cancelar]').forEach(b => {
    b.onclick = () => ocupado(b, async () => {
      await api(`/docente/recordatorios/${b.dataset.cancelar}`, { method: 'DELETE' });
      recLista.innerHTML = recordatoriosHtml(await api('/docente/recordatorios'));
      enlazarCancelar();
    });
  });
  if (recLista) enlazarCancelar();
  if (rec) rec.onsubmit = e => {
    e.preventDefault();
    const v = Object.fromEntries(new FormData(rec));
    ocupado(e.submitter, async () => {
      await api('/docente/recordatorios', { method: 'POST', body: { seccionId: Number(v.seccion), mensaje: v.mensaje, enviarEn: v.enviarEn } });
      rec.reset();
      aviso('Recordatorio programado: se enviará por correo a los alumnos de la sección.', true);
      recLista.innerHTML = recordatoriosHtml(await api('/docente/recordatorios'));
      enlazarCancelar();
    });
  };
}
