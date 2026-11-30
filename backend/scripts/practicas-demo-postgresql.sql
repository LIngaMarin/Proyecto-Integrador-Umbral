-- Banco ficticio del perfil integrado. Ejecutar después de cargar la demo de Django
-- y migrar Spring Boot. No cambia preguntas ni respuestas que ya existen.
BEGIN;

-- Renombra el banco cargado con la versión anterior, conservando sus IDs.
UPDATE umbral_web.preguntas q SET tema = nombres.curso
FROM public.adm_perfil p
JOIN public.auth_user u ON u.id = p.user_id
JOIN (VALUES
    ('carlos.ramirez', 'Algebra demo', 'Matemática'),
    ('lucia.fernandez', 'Fisica demo', 'Física'),
    ('jorge.salazar', 'Quimica demo', 'Química'),
    ('patricia.huaman', 'Comunicacion demo', 'Comunicación')
) nombres(cuenta, anterior, curso) ON u.email = nombres.cuenta || '@demo.umbral.pe'
WHERE p.id = q.docente_id AND p.rol = 'DOCENTE' AND q.tema = nombres.anterior;

WITH niveles(nivel, grado) AS (
    VALUES ('FACIL', 1), ('INTERMEDIO', 2), ('DIFICIL', 3)
), numeros AS (
    SELECT n, 2 + n % 11 AS factor, 3 * n + 7 AS magnitud
    FROM generate_series(1, 120) n
), numericos AS (
    SELECT 'carlos.ramirez' AS cuenta, 'Matemática' AS tema, nivel,
           format('Resuelve %sx + %s = %s.', grado + n % 7, magnitud, (grado + n % 7) * n + magnitud) AS enunciado,
           n AS respuesta,
           format('Resta %s a ambos lados y divide entre %s. Obtienes x = %s.', magnitud, grado + n % 7, n) AS pasos
    FROM numeros CROSS JOIN niveles
    UNION ALL
    SELECT 'lucia.fernandez', 'Física', nivel,
           CASE grado
               WHEN 1 THEN format('Un ciclista mantiene %s m/s durante %s s. ¿Qué distancia recorre en metros?', factor, magnitud)
               WHEN 2 THEN format('Un móvil parte del reposo y alcanza %s m/s en %s s con aceleración constante. ¿Cuál es su aceleración en m/s²?', factor * magnitud, magnitud)
               ELSE format('Una fuerza constante de %s N desplaza un objeto %s m en la misma dirección. ¿Cuánto trabajo realiza en julios?', magnitud, factor)
           END,
           CASE WHEN grado = 2 THEN factor ELSE factor * magnitud END,
           CASE grado
               WHEN 1 THEN format('Multiplica velocidad por tiempo: %s × %s = %s m.', factor, magnitud, factor * magnitud)
               WHEN 2 THEN format('Divide el cambio de velocidad entre el tiempo: %s ÷ %s = %s m/s².', factor * magnitud, magnitud, factor)
               ELSE format('La fuerza y el desplazamiento van en la misma dirección. W = F × d = %s × %s = %s J.', magnitud, factor, factor * magnitud)
           END
    FROM numeros CROSS JOIN niveles
    UNION ALL
    SELECT 'jorge.salazar', 'Química', nivel,
           CASE grado
               WHEN 1 THEN format('Una muestra de agua contiene %s moléculas. Cada molécula H₂O tiene dos átomos de hidrógeno. ¿Cuántos átomos de hidrógeno hay?', magnitud)
               WHEN 2 THEN format('La masa molar del agua es aproximadamente 18 g/mol. ¿Cuántos gramos pesan %s moles de agua?', magnitud)
               ELSE format('Se disuelven %s moles de soluto hasta obtener %s L de solución. ¿Cuál es la concentración en mol/L?', magnitud * factor, magnitud)
           END,
           CASE grado WHEN 1 THEN magnitud * 2 WHEN 2 THEN magnitud * 18 ELSE factor END,
           CASE grado
               WHEN 1 THEN format('Multiplica el número de moléculas por dos: %s × 2 = %s átomos.', magnitud, magnitud * 2)
               WHEN 2 THEN format('Multiplica los moles por la masa molar: %s × 18 = %s g.', magnitud, magnitud * 18)
               ELSE format('Divide los moles de soluto entre los litros de solución: %s ÷ %s = %s mol/L.', magnitud * factor, magnitud, factor)
           END
    FROM numeros CROSS JOIN niveles
), verbos(raiz) AS (
    VALUES ('cant'), ('bail'), ('dibuj'), ('pint'), ('salt'), ('camin'),
           ('mir'), ('ensay'), ('trabaj'), ('descans'), ('estudi'), ('convers')
), contextos(contexto) AS (
    VALUES ('en el taller'), ('durante la jornada'), ('en la escuela'), ('en casa'),
           ('en el patio'), ('con el equipo'), ('en la mañana'), ('por la tarde'),
           ('antes de la reunión'), ('después de clase')
), comunicacion AS (
    SELECT 'patricia.huaman' AS cuenta, 'Comunicación' AS tema, nivel,
           format('Completa con el verbo «%sar» en %s del indicativo: «Yo ___ %s».',
               raiz, CASE grado WHEN 1 THEN 'presente' WHEN 2 THEN 'pretérito perfecto simple' ELSE 'futuro simple' END,
               contexto) AS enunciado,
           raiz || CASE grado WHEN 1 THEN 'o' WHEN 2 THEN 'é' ELSE 'aré' END AS respuesta,
           ARRAY[raiz || 'o', raiz || 'é', raiz || 'aré', raiz || 'amos'] AS alternativas,
           CASE grado WHEN 1 THEN 'En presente, los verbos regulares en -ar usan -o con «yo».'
                      WHEN 2 THEN 'En pretérito perfecto simple, los verbos regulares en -ar usan -é con «yo».'
                      ELSE 'En futuro simple, añade -é al infinitivo: «yo» más el verbo terminado en -aré.'
           END AS pasos
    FROM verbos CROSS JOIN contextos CROSS JOIN niveles
), catalogo AS (
    SELECT cuenta, tema, nivel, enunciado, respuesta::text AS respuesta,
           ARRAY[(respuesta - 1)::text, respuesta::text, (respuesta + 1)::text, (respuesta + 2)::text] AS alternativas, pasos
    FROM numericos
    UNION ALL
    SELECT cuenta, tema, nivel, enunciado, respuesta, alternativas, pasos FROM comunicacion
), ejercicios AS (
    SELECT p.id AS docente_id, c.*
    FROM catalogo c
    JOIN public.auth_user u ON u.email = c.cuenta || '@demo.umbral.pe'
    JOIN public.adm_perfil p ON p.user_id = u.id AND p.rol = 'DOCENTE'
), nuevas AS (
    INSERT INTO umbral_web.preguntas
        (enunciado, tema, dificultad, respuesta_correcta, estado, docente_id, fecha_creacion)
    SELECT e.enunciado, e.tema, e.nivel, e.respuesta, 'APROBADA', e.docente_id, CURRENT_TIMESTAMP
    FROM ejercicios e
    WHERE NOT EXISTS (
        SELECT 1 FROM umbral_web.preguntas q
        WHERE q.docente_id = e.docente_id AND q.tema = e.tema
          AND q.dificultad = e.nivel AND q.enunciado = e.enunciado
    )
    RETURNING id, docente_id, enunciado, tema, dificultad
), datos AS (
    SELECT n.id, e.alternativas, e.pasos FROM nuevas n JOIN ejercicios e
      ON e.docente_id = n.docente_id AND e.tema = n.tema
      AND e.nivel = n.dificultad AND e.enunciado = n.enunciado
), opciones AS (
    INSERT INTO umbral_web.pregunta_opciones (pregunta_id, opciones)
    SELECT d.id, opcion FROM datos d CROSS JOIN LATERAL unnest(d.alternativas) o(opcion)
    ORDER BY d.id, random()
)
INSERT INTO umbral_web.solucionarios (pregunta_id, paso_a_paso, estado)
SELECT id, pasos, 'APROBADO' FROM datos;

COMMIT;
