-- Datos ficticios para el perfil integrado. Ejecutar conectado a umbral_admin
-- después de cargar la demo de Django y ejecutar las migraciones de Spring Boot.
-- Publica 20 ecuaciones verificables por nivel para el docente de Matemática demo.
WITH ejercicios AS (
    SELECT p.id AS docente_id, d.nivel,
           d.coeficiente || 'x + ' || (n + 2) || ' = ' ||
               (d.coeficiente * n + n + 2) AS enunciado,
           n::text AS respuesta, d.coeficiente, n + 2 AS termino
    FROM public.adm_perfil p JOIN public.auth_user u ON u.id = p.user_id
    CROSS JOIN (VALUES ('FACIL', 1), ('INTERMEDIO', 2), ('DIFICIL', 5)) d(nivel, coeficiente)
    CROSS JOIN generate_series(1, 20) n
    WHERE u.email = 'carlos.ramirez@demo.umbral.pe' AND p.rol = 'DOCENTE'
), nuevas AS (
    INSERT INTO umbral_web.preguntas
        (enunciado, tema, dificultad, respuesta_correcta, estado, docente_id, fecha_creacion)
    SELECT e.enunciado, 'Algebra demo', e.nivel, e.respuesta, 'APROBADA', e.docente_id, CURRENT_TIMESTAMP
    FROM ejercicios e
    WHERE NOT EXISTS (
        SELECT 1 FROM umbral_web.preguntas q
        WHERE q.docente_id = e.docente_id AND q.tema = 'Algebra demo'
          AND q.dificultad = e.nivel AND q.enunciado = e.enunciado
    )
    RETURNING id, docente_id, enunciado, dificultad, respuesta_correcta
), opciones AS (
    INSERT INTO umbral_web.pregunta_opciones (pregunta_id, opciones)
    SELECT n.id, (n.respuesta_correcta::int + salto)::text
    FROM nuevas n CROSS JOIN (VALUES (-1), (0), (1), (2)) o(salto)
)
INSERT INTO umbral_web.solucionarios (pregunta_id, paso_a_paso, estado)
SELECT n.id,
       'Restamos ' || e.termino || ' a ambos lados. Dividimos el resultado entre ' ||
       e.coeficiente || '. Así obtenemos x = ' || n.respuesta_correcta || '.',
       'APROBADO'
FROM nuevas n JOIN ejercicios e ON e.docente_id = n.docente_id
  AND e.enunciado = n.enunciado AND e.nivel = n.dificultad;
