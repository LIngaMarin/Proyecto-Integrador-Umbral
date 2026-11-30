-- Banco ficticio del perfil integrado. Ejecutar después de cargar la demo de Django
-- y migrar Spring Boot. El cargador integrado ejecuta este archivo en una transacción.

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
), comunicacion(nivel, habilidad, enunciado, respuesta, distractor_1, distractor_2, distractor_3, pasos) AS (
    -- Preguntas originales para comprensión, lenguaje, literatura y argumentación.
    VALUES
    ('FACIL', 'Lenguaje', '¿Cuál de estas palabras es esdrújula?', 'Teléfono', 'Reloj', 'Papel', 'Ventana', 'La sílaba tónica de «teléfono» es «lé», la antepenúltima.'),
    ('FACIL', 'Literatura', 'En «Tus ojos son dos luceros», ¿qué recurso predomina?', 'Metáfora', 'Hipérbole numérica', 'Enumeración', 'Onomatopeya', 'La expresión identifica los ojos con luceros para destacar su brillo.'),
    ('FACIL', 'Lenguaje', 'Elige el conector adecuado: «El camino estaba cerrado; ___, tomamos otra ruta».', 'por eso', 'sin embargo', 'en cambio', 'aunque', 'La segunda oración expresa una consecuencia del cierre.'),
    ('FACIL', 'Lenguaje', 'En «Llegó temprano porque tenía una cita», ¿qué relación establece «porque»?', 'Causa', 'Oposición', 'Comparación', 'Finalidad', 'La cita se presenta como motivo de la llegada temprana.'),
    ('FACIL', 'Literatura', '¿En qué ejemplo hay personificación?', 'El viento susurró entre los árboles.', 'Las piedras estaban tibias.', 'La calle medía dos cuadras.', 'Había hojas junto al río.', 'Susurrar atribuye al viento una acción humana.'),
    ('FACIL', 'Lenguaje', '¿Qué palabra contiene un hiato?', 'país', 'puerta', 'cielo', 'aire', 'En «país» la a y la í pertenecen a sílabas distintas.'),
    ('FACIL', 'Lenguaje', 'En «Ayer entrevistamos a la directora», ¿qué palabra indica tiempo?', 'Ayer', 'entrevistamos', 'directora', 'la', '«Ayer» sitúa la entrevista en el tiempo.'),
    ('FACIL', 'Literatura', '¿Qué fragmento se presenta como diálogo directo?', '—Volveré al amanecer —dijo Elisa.', 'Elisa dijo que volvería.', 'El regreso de Elisa fue anunciado.', 'Se esperaba el regreso de Elisa.', 'El diálogo directo reproduce las palabras del personaje.'),
    ('FACIL', 'Lenguaje', '¿Qué alternativa separa correctamente el vocativo?', 'Lucía, revisa el informe.', 'Lucía revisa, el informe.', 'Lucía revisa el, informe.', 'Lucía revisa el informe,', 'La coma separa el nombre de la persona a quien se habla.'),
    ('FACIL', 'Lenguaje', 'En «No olvides traer el cuaderno», ¿cuál es la intención principal?', 'Indicar al destinatario una acción.', 'Describir un cuaderno.', 'Narrar una experiencia.', 'Definir qué es un cuaderno.', 'El enunciado busca orientar la conducta del destinatario.'),
    ('INTERMEDIO', 'Lenguaje', '¿Qué versión evita un error de concordancia?', 'Hubo varias propuestas durante la reunión.', 'Hubieron varias propuestas durante la reunión.', 'Habían varias propuestas durante la reunión.', 'Habrán varias propuestas durante la reunión.', 'Cuando haber expresa existencia, se usa en singular.'),
    ('INTERMEDIO', 'Literatura', '«Caminé hasta la plaza. No sabía qué pensaban quienes me observaban». ¿Qué tipo de narrador interviene?', 'Un narrador personaje en primera persona.', 'Un narrador omnisciente en tercera persona.', 'Un narrador externo que conoce todos los pensamientos.', 'Un narrador en segunda persona.', 'La primera persona participa en la acción y declara que desconoce pensamientos ajenos.'),
    ('INTERMEDIO', 'Lenguaje', 'Elige la oración en la que «aun» equivale a «incluso».', 'Aun con poca luz, distinguió la salida.', 'Aún están esperando la respuesta.', 'Aún no llega el tren.', '¿Aún guardas ese boleto?', '«Aun con poca luz» significa «incluso con poca luz» y se escribe sin tilde.'),
    ('INTERMEDIO', 'Lenguaje', 'En «Camila llamó a Irene cuando salió del laboratorio», ¿qué causa la ambigüedad?', 'El sujeto omitido de «salió» puede referirse a dos personas.', 'La forma «llamó» puede estar en dos tiempos verbales.', 'El laboratorio carece de un adjetivo.', 'Los dos nombres propios son vocativos.', 'Tanto Camila como Irene son antecedentes plausibles del sujeto omitido.'),
    ('INTERMEDIO', 'Literatura', '«Hoy regreso al puerto. Hace veinte años partí de ese mismo muelle». ¿Qué organización temporal aparece?', 'Un salto retrospectivo.', 'Una anticipación del desenlace.', 'Una narración simultánea sin cambios temporales.', 'Una enumeración de escenas futuras.', 'El segundo enunciado retrocede a un hecho anterior al regreso.'),
    ('INTERMEDIO', 'Lenguaje', 'En «El corredor quedó descalificado, es decir, no podrá seguir compitiendo», ¿qué función tiene «es decir»?', 'Reformular una idea para aclararla.', 'Introducir una causa independiente.', 'Señalar una oposición.', 'Enumerar acciones sucesivas.', 'La segunda formulación hace explícita la consecuencia de la descalificación.'),
    ('INTERMEDIO', 'Lenguaje', '¿Qué enunciado presenta una opinión y no un hecho directamente comprobable?', 'La edición revisada resulta mucho más clara.', 'La edición revisada tiene 120 páginas.', 'La edición revisada salió en junio.', 'La edición revisada incluye cinco anexos.', 'La valoración de claridad requiere un criterio y puede variar según el lector.'),
    ('INTERMEDIO', 'Literatura', 'En «Las voces se apagaron. Solo quedaba el reloj repitiendo su golpe», ¿qué efecto produce el contraste?', 'Destaca el silencio al aislar un único sonido.', 'Acelera la acción con muchos acontecimientos.', 'Convierte al reloj en el narrador.', 'Indica que la escena ocurre al aire libre.', 'La desaparición de las voces hace perceptible el sonido que permanece.'),
    ('INTERMEDIO', 'Lenguaje', '¿Qué conector mantiene la relación de concesión en «___ llovía, el partido continuó»?', 'Aunque', 'Puesto que', 'Siempre que', 'De modo que', 'La lluvia constituye un obstáculo que no impide la continuación.'),
    ('INTERMEDIO', 'Lenguaje', 'En «Compré dos cuadernos y Ana, tres», ¿qué elemento se omite en el segundo miembro?', 'El verbo «compró».', 'El nombre «Ana».', 'El adverbio «ayer».', 'La conjunción «y».', 'La coma señala la elipsis de la forma verbal recuperable por el contexto.'),
    ('DIFICIL', 'Lenguaje', '«Mi hermano dejó de publicar reseñas». ¿Qué presupuesto se mantiene al preguntar «¿Dejó de publicar reseñas?»?', 'Que antes publicaba reseñas.', 'Que ahora publica reseñas.', 'Que sus reseñas eran anónimas.', 'Que nadie leía sus reseñas.', '«Dejar de» presupone la realización previa de la actividad.'),
    ('DIFICIL', 'Literatura', '«¡Qué puntual!», dice el personaje al invitado que llega dos horas tarde. ¿Cómo se construye la ironía?', 'El elogio aparente contradice la situación y comunica una crítica.', 'El personaje ignora cuánto tiempo pasó.', 'El narrador afirma que el invitado fue puntual.', 'La frase anticipa que el invitado llegará temprano.', 'La situación invierte el sentido literal del elogio.'),
    ('DIFICIL', 'Lenguaje', '«Los estudiantes que entregaron a tiempo recibieron comentarios». ¿Qué cambia si se añade una coma antes de «que» y otra después de «tiempo»?', 'La entrega a tiempo se presenta como información sobre todos los estudiantes mencionados.', 'La oración pasa a indicar que nadie recibió comentarios.', '«A tiempo» modifica exclusivamente a «recibieron».', 'La frase deja de tener sujeto.', 'Con comas, la relativa es explicativa. Sin comas, selecciona un subconjunto.'),
    ('DIFICIL', 'Argumentación', '«Esta propuesta es mala porque su autor perdió las elecciones». ¿Cuál es el problema del argumento?', 'Descalifica al autor sin examinar la propuesta.', 'Deduce una causa a partir de un estudio controlado.', 'Compara los costos de dos propuestas.', 'Expone un contraejemplo pertinente.', 'La trayectoria electoral no demuestra que el contenido de la propuesta sea malo.'),
    ('DIFICIL', 'Lenguaje', 'En «Solo Marta leyó el informe», ¿qué queda excluido por la posición de «solo»?', 'Que otra persona leyera el informe.', 'Que Marta leyera otros textos.', 'Que Marta comentara el informe.', 'Que existieran otros informes.', '«Solo» focaliza el sujeto Marta, no el objeto ni otras acciones.'),
    ('DIFICIL', 'Literatura', 'Al inicio, la protagonista entrega una carta cerrada. Al final, descubre que el destinatario había muerto antes de recibirla. ¿Qué efecto cumple la revelación?', 'Obliga a reinterpretar retrospectivamente el gesto inicial.', 'Introduce un narrador omnisciente distinto.', 'Convierte la carta en un diálogo directo.', 'Elimina toda relación entre el inicio y el final.', 'La revelación cambia el sentido del envío sin cambiar el hecho ya narrado.'),
    ('DIFICIL', 'Argumentación', '«Si el sensor funciona, la alarma se enciende. La alarma se encendió; por tanto, el sensor funciona». ¿Qué objeción es pertinente?', 'La alarma pudo activarse por otra causa.', 'El enunciado afirma que la alarma nunca se enciende.', 'La conclusión repite exactamente la primera premisa.', 'Las premisas no mencionan ningún sensor.', 'El enunciado condicional no establece que el sensor sea la única causa posible.'),
    ('DIFICIL', 'Lenguaje', '«Es cierto que el plan reduce costos; sin embargo, elimina un servicio importante». ¿Qué orientación argumentativa introduce «sin embargo»?', 'Da más peso a la objeción sobre la pérdida del servicio.', 'Explica cómo se calcularon los costos.', 'Niega explícitamente que el plan reduzca costos.', 'Enumera dos ventajas equivalentes.', 'La segunda parte introduce la objeción que orienta la valoración del plan.'),
    ('DIFICIL', 'Literatura', 'Un narrador afirma: «Casi nadie me miró», pero en su relato todos los presentes reaccionan al verlo. ¿Qué lectura se justifica?', 'Hay señales que ponen en duda la fiabilidad de su versión.', 'El narrador conoce con certeza lo que todos piensan.', 'No hay indicio de discrepancia en el relato.', 'La historia carece de perspectiva narrativa.', 'La contradicción entre lo afirmado y lo narrado invita a desconfiar de su interpretación.'),
    ('DIFICIL', 'Argumentación', '«Una persona dejó de usar el transporte público tras una demora. Por lo tanto, la mayoría lo abandonará». ¿Qué falta para sostener la conclusión?', 'Datos de una muestra representativa sobre el comportamiento de los usuarios.', 'Una descripción más larga de la persona entrevistada.', 'Una nueva definición de la palabra «demora».', 'La hora exacta a la que ocurrió la demora.', 'Un caso individual no permite estimar la conducta de una mayoría.'),
    ('FACIL', 'Comprensión literal', 'En el barrio, la biblioteca amplió su horario hasta las ocho. Durante el primer mes aumentaron las visitas después de las seis, aunque los préstamos diarios se mantuvieron estables.

¿Qué indicador aumentó?', 'Las visitas después de las seis', 'Los préstamos diarios', 'El número de bibliotecas', 'Las visitas antes de la apertura', 'El dato se indica de forma explícita en el texto: Las visitas después de las seis'),
    ('INTERMEDIO', 'Inferencia', 'En el barrio, la biblioteca amplió su horario hasta las ocho. Durante el primer mes aumentaron las visitas después de las seis, aunque los préstamos diarios se mantuvieron estables.

¿Qué explica mejor la diferencia entre ambos indicadores?', 'Parte de quienes llegan puede usar la sala sin llevar libros.', 'Toda visita nueva generó un préstamo.', 'La biblioteca eliminó el servicio de préstamos.', 'Las visitas dejaron de registrarse.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: Parte de quienes llegan puede usar la sala sin llevar libros.'),
    ('DIFICIL', 'Lectura crítica', 'En el barrio, la biblioteca amplió su horario hasta las ocho. Durante el primer mes aumentaron las visitas después de las seis, aunque los préstamos diarios se mantuvieron estables.

¿Qué dato permitiría evaluar mejor el uso de la sala?', 'El número de lectores que permanecen en la sala por horario.', 'El precio de los libros en una librería vecina.', 'La edad del edificio.', 'El número de calles del barrio.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: El número de lectores que permanecen en la sala por horario.'),
    ('FACIL', 'Comprensión literal', 'El municipio plantó árboles en dos avenidas. Un año después, los vecinos de la primera reportaron más sombra. En la segunda, varios árboles se secaron porque el riego se interrumpió.

¿Por qué se secaron varios árboles?', 'Porque se interrumpió el riego.', 'Porque fueron trasladados.', 'Porque había demasiada sombra.', 'Porque los vecinos los podaron.', 'El dato se indica de forma explícita en el texto: Porque se interrumpió el riego.'),
    ('INTERMEDIO', 'Inferencia', 'El municipio plantó árboles en dos avenidas. Un año después, los vecinos de la primera reportaron más sombra. En la segunda, varios árboles se secaron porque el riego se interrumpió.

¿Qué condición resulta importante para sostener el beneficio?', 'Mantener el cuidado de los árboles después de plantarlos.', 'Instalar los árboles únicamente de noche.', 'Plantar siempre en la primera avenida.', 'Medir la sombra una sola vez.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: Mantener el cuidado de los árboles después de plantarlos.'),
    ('DIFICIL', 'Lectura crítica', 'El municipio plantó árboles en dos avenidas. Un año después, los vecinos de la primera reportaron más sombra. En la segunda, varios árboles se secaron porque el riego se interrumpió.

¿Qué conclusión evita generalizar a partir de la primera avenida?', 'La sombra puede aumentar si los árboles sobreviven y se desarrollan.', 'Toda plantación urbana aumenta la sombra al año.', 'La especie elegida explica por sí sola ambos resultados.', 'La segunda avenida demuestra que plantar árboles siempre fracasa.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: La sombra puede aumentar si los árboles sobreviven y se desarrollan.'),
    ('FACIL', 'Comprensión literal', 'En una encuesta digital, el 82 % de los participantes prefirió recibir avisos por correo. La encuesta se difundió únicamente por el boletín electrónico de la institución.

¿Dónde se difundió la encuesta?', 'En el boletín electrónico.', 'En las aulas.', 'En los buzones físicos.', 'En la radio.', 'El dato se indica de forma explícita en el texto: En el boletín electrónico.'),
    ('INTERMEDIO', 'Inferencia', 'En una encuesta digital, el 82 % de los participantes prefirió recibir avisos por correo. La encuesta se difundió únicamente por el boletín electrónico de la institución.

¿Qué grupo pudo quedar subrepresentado?', 'Quienes no consultan el boletín electrónico.', 'Quienes respondieron que prefieren el correo.', 'El personal que publicó los resultados.', 'Los participantes que ya reciben el boletín.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: Quienes no consultan el boletín electrónico.'),
    ('DIFICIL', 'Lectura crítica', 'En una encuesta digital, el 82 % de los participantes prefirió recibir avisos por correo. La encuesta se difundió únicamente por el boletín electrónico de la institución.

¿Qué cambio mejoraría la representatividad?', 'Seleccionar una muestra de usuarios y contactarlos por varios medios.', 'Reenviar la encuesta al mismo boletín.', 'Quitar la opción de avisos impresos.', 'Contar dos veces a quienes respondieron primero.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Seleccionar una muestra de usuarios y contactarlos por varios medios.'),
    ('FACIL', 'Comprensión literal', 'Tras una lluvia intensa se cerró un sendero. El aviso indicó que reabriría cuando se inspeccionaran los taludes. Algunos visitantes interpretaron que abriría en cuanto dejara de llover.

¿Qué debía ocurrir antes de reabrir?', 'Una inspección de los taludes.', 'Otro aguacero.', 'La salida de los visitantes.', 'La recepción de una queja.', 'El dato se indica de forma explícita en el texto: Una inspección de los taludes.'),
    ('INTERMEDIO', 'Inferencia', 'Tras una lluvia intensa se cerró un sendero. El aviso indicó que reabriría cuando se inspeccionaran los taludes. Algunos visitantes interpretaron que abriría en cuanto dejara de llover.

¿Cuál fue la confusión de los visitantes?', 'Tomaron el fin de la lluvia como condición suficiente.', 'Pensaron que la inspección ya se había hecho.', 'Supusieron que el sendero estaba en otra localidad.', 'Entendieron que el cierre duraría todo el año.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: Tomaron el fin de la lluvia como condición suficiente.'),
    ('DIFICIL', 'Lectura crítica', 'Tras una lluvia intensa se cerró un sendero. El aviso indicó que reabriría cuando se inspeccionaran los taludes. Algunos visitantes interpretaron que abriría en cuanto dejara de llover.

¿Qué reformulación conserva la condición y reduce la ambigüedad?', 'Cuando termine la inspección de los taludes, se informará la reapertura.', 'El sendero abrirá al cesar la lluvia.', 'Se inspeccionarán los taludes después de reabrir.', 'La lluvia no afectará el horario del sendero.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Cuando termine la inspección de los taludes, se informará la reapertura.'),
    ('FACIL', 'Comprensión literal', 'Un grupo ensayó dos métodos de estudio. Un grupo se examinó al día siguiente y el otro, una semana después. El informe atribuyó la diferencia de notas solo al método.

¿Qué cambió además del método?', 'El tiempo entre el estudio y el examen.', 'La asignatura descrita.', 'El número de métodos.', 'El tipo de informe.', 'El dato se indica de forma explícita en el texto: El tiempo entre el estudio y el examen.'),
    ('INTERMEDIO', 'Inferencia', 'Un grupo ensayó dos métodos de estudio. Un grupo se examinó al día siguiente y el otro, una semana después. El informe atribuyó la diferencia de notas solo al método.

¿Por qué la comparación es insuficiente?', 'El tiempo transcurrido también pudo afectar las notas.', 'Los estudiantes usaron un solo método.', 'Los resultados no contienen ninguna diferencia.', 'Los exámenes se aplicaron a la misma hora.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: El tiempo transcurrido también pudo afectar las notas.'),
    ('DIFICIL', 'Lectura crítica', 'Un grupo ensayó dos métodos de estudio. Un grupo se examinó al día siguiente y el otro, una semana después. El informe atribuyó la diferencia de notas solo al método.

¿Qué diseño pondría a prueba la afirmación del informe?', 'Comparar ambos métodos con el mismo intervalo antes del examen.', 'Aplicar un examen diferente a cada grupo.', 'Eliminar el grupo con menor nota.', 'Cambiar a la vez el tiempo y el contenido.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Comparar ambos métodos con el mismo intervalo antes del examen.'),
    ('FACIL', 'Comprensión literal', 'El boletín recomendó reparar aparatos cuando el repuesto costara poco y hubiera servicio técnico. También reconoció que, para equipos muy ineficientes, reemplazar podía reducir el consumo total.

¿Cuándo admitía el boletín que reemplazar podía ser conveniente?', 'Cuando el equipo era muy ineficiente.', 'Cuando había un repuesto económico.', 'Cuando se encontraba servicio técnico.', 'Cuando el aparato era nuevo.', 'El dato se indica de forma explícita en el texto: Cuando el equipo era muy ineficiente.'),
    ('INTERMEDIO', 'Inferencia', 'El boletín recomendó reparar aparatos cuando el repuesto costara poco y hubiera servicio técnico. También reconoció que, para equipos muy ineficientes, reemplazar podía reducir el consumo total.

¿Qué resume mejor la recomendación?', 'La decisión depende de costos, reparación y consumo energético.', 'La reparación exige comprar siempre un aparato nuevo.', 'El consumo energético no influye en la decisión.', 'Todo reemplazo incrementa el consumo total.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: La decisión depende de costos, reparación y consumo energético.'),
    ('DIFICIL', 'Lectura crítica', 'El boletín recomendó reparar aparatos cuando el repuesto costara poco y hubiera servicio técnico. También reconoció que, para equipos muy ineficientes, reemplazar podía reducir el consumo total.

¿Qué función cumple la mención de equipos ineficientes?', 'Introduce una excepción que limita el alcance de la recomendación.', 'Demuestra que no existen repuestos.', 'Refuta que haya servicio técnico.', 'Presenta una causa del bajo costo del repuesto.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Introduce una excepción que limita el alcance de la recomendación.'),
    ('FACIL', 'Comprensión literal', 'El museo incorporó audioguías con descripciones de las obras. El personal mantuvo las cédulas escritas porque algunos visitantes preferían leer y otros necesitaban consultar nombres o fechas exactas.

¿Qué recurso conservó el museo?', 'Las cédulas escritas.', 'Las entradas gratuitas.', 'Las visitas nocturnas.', 'Los mapas impresos.', 'El dato se indica de forma explícita en el texto: Las cédulas escritas.'),
    ('INTERMEDIO', 'Inferencia', 'El museo incorporó audioguías con descripciones de las obras. El personal mantuvo las cédulas escritas porque algunos visitantes preferían leer y otros necesitaban consultar nombres o fechas exactas.

¿Qué finalidad tiene combinar ambos recursos?', 'Adaptar la visita a distintas necesidades de consulta.', 'Impedir que los visitantes escuchen las audioguías.', 'Duplicar el precio de la entrada.', 'Sustituir la información sobre las obras.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: Adaptar la visita a distintas necesidades de consulta.'),
    ('DIFICIL', 'Lectura crítica', 'El museo incorporó audioguías con descripciones de las obras. El personal mantuvo las cédulas escritas porque algunos visitantes preferían leer y otros necesitaban consultar nombres o fechas exactas.

¿Qué evidencia apoyaría que el formato combinado mejora la accesibilidad?', 'Que más visitantes con necesidades distintas logran consultar la información.', 'Que se vendieron más entradas durante una feria cercana.', 'Que las cédulas pesan menos.', 'Que las obras cambiaron de lugar.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Que más visitantes con necesidades distintas logran consultar la información.'),
    ('FACIL', 'Comprensión literal', 'La directora propuso entregar informes breves cada viernes. Dos integrantes señalaron que necesitaban los datos del proveedor, que solían llegar el lunes. Se acordó entregar el viernes un avance y completar el informe el martes.

¿Qué se entregaría el viernes?', 'Un avance.', 'El informe completo.', 'Los datos del proveedor.', 'Una solicitud de pago.', 'El dato se indica de forma explícita en el texto: Un avance.'),
    ('INTERMEDIO', 'Inferencia', 'La directora propuso entregar informes breves cada viernes. Dos integrantes señalaron que necesitaban los datos del proveedor, que solían llegar el lunes. Se acordó entregar el viernes un avance y completar el informe el martes.

¿Qué intenta resolver el acuerdo?', 'Conservar una entrega temprana y esperar los datos para cerrar el informe.', 'Evitar que el equipo vuelva a elaborar informes.', 'Hacer que el proveedor entregue siempre antes del viernes.', 'Cambiar el formato de los datos del proveedor.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: Conservar una entrega temprana y esperar los datos para cerrar el informe.'),
    ('DIFICIL', 'Lectura crítica', 'La directora propuso entregar informes breves cada viernes. Dos integrantes señalaron que necesitaban los datos del proveedor, que solían llegar el lunes. Se acordó entregar el viernes un avance y completar el informe el martes.

¿Qué enunciado reproduce el acuerdo con precisión?', 'Presentaremos avances los viernes y completaremos los informes los martes.', 'Presentaremos los informes completos antes de recibir los datos.', 'El martes se entregará únicamente el avance.', 'Cada integrante elegirá su propio plazo de entrega.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Presentaremos avances los viernes y completaremos los informes los martes.'),
    ('FACIL', 'Comprensión literal', 'Una campaña redujo la entrega de bolsas en mercados. Al mismo tiempo, varios puestos comenzaron a cobrar por cada bolsa. El balance registró un descenso, sin medir el efecto de cada medida por separado.

¿Qué tendencia registró el balance?', 'Disminuyó la entrega de bolsas.', 'Aumentó la entrega de bolsas.', 'El cobro se eliminó.', 'El número de puestos se duplicó.', 'El dato se indica de forma explícita en el texto: Disminuyó la entrega de bolsas.'),
    ('INTERMEDIO', 'Inferencia', 'Una campaña redujo la entrega de bolsas en mercados. Al mismo tiempo, varios puestos comenzaron a cobrar por cada bolsa. El balance registró un descenso, sin medir el efecto de cada medida por separado.

¿Qué afirmación admite el balance?', 'La reducción coincidió con dos medidas distintas.', 'El cobro fue la única causa del descenso.', 'La campaña no tuvo ningún efecto.', 'El impacto de cada medida ya se calculó.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: La reducción coincidió con dos medidas distintas.'),
    ('DIFICIL', 'Lectura crítica', 'Una campaña redujo la entrega de bolsas en mercados. Al mismo tiempo, varios puestos comenzaron a cobrar por cada bolsa. El balance registró un descenso, sin medir el efecto de cada medida por separado.

¿Qué dato ayudaría a separar los efectos?', 'La evolución en puestos comparables que aplicaron solo una medida cada uno.', 'La fecha de apertura del mercado municipal.', 'La cantidad de puestos que venden frutas.', 'El tamaño promedio de las bolsas antes de la campaña.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: La evolución en puestos comparables que aplicaron solo una medida cada uno.'),
    ('FACIL', 'Comprensión literal', 'El periódico presentó un estudio sobre ruido y sueño. Su titular afirmaba que el ruido causaba insomnio. El estudio solo había observado que ambos fenómenos aparecían juntos con más frecuencia.

¿Qué había observado el estudio?', 'Que el ruido y los problemas de sueño aparecían juntos con más frecuencia.', 'Que todos los encuestados dormían mal.', 'Que el ruido nunca afectaba el descanso.', 'Que el titular era parte del estudio.', 'El dato se indica de forma explícita en el texto: Que el ruido y los problemas de sueño aparecían juntos con más frecuencia.'),
    ('INTERMEDIO', 'Inferencia', 'El periódico presentó un estudio sobre ruido y sueño. Su titular afirmaba que el ruido causaba insomnio. El estudio solo había observado que ambos fenómenos aparecían juntos con más frecuencia.

¿Qué diferencia al titular del estudio?', 'El titular afirma una causa que el estudio no demostró.', 'El titular evita referirse al ruido.', 'El estudio describe únicamente una intervención médica.', 'El estudio niega que haya relación entre los fenómenos.', 'La inferencia debe apoyarse en las pistas del texto. La opción que las reúne es: El titular afirma una causa que el estudio no demostró.'),
    ('DIFICIL', 'Lectura crítica', 'El periódico presentó un estudio sobre ruido y sueño. Su titular afirmaba que el ruido causaba insomnio. El estudio solo había observado que ambos fenómenos aparecían juntos con más frecuencia.

¿Qué titular refleja el alcance del estudio?', 'Un estudio encuentra una asociación entre ruido y problemas de sueño.', 'El ruido provoca insomnio en todos los casos.', 'Dormir poco aumenta necesariamente el ruido.', 'Una investigación descarta toda relación entre ruido y sueño.', 'La alternativa respeta el alcance del texto y las condiciones planteadas: Un estudio encuentra una asociación entre ruido y problemas de sueño.')
), catalogo AS (
    SELECT cuenta, tema, nivel, enunciado, respuesta::text AS respuesta,
           ARRAY[(respuesta - 1)::text, respuesta::text, (respuesta + 1)::text, (respuesta + 2)::text] AS alternativas, pasos
    FROM numericos
    UNION ALL
    SELECT 'patricia.huaman', 'Comunicación', nivel,
           habilidad || chr(10) || chr(10) || enunciado,
           respuesta, ARRAY[respuesta, distractor_1, distractor_2, distractor_3], pasos
    FROM comunicacion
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

-- Agenda ficticia compartida con Django. Completa hasta tres fechas por mes,
-- contando simulacros existentes para no duplicar el calendario ya cargado.
WITH meses AS (
    SELECT date_trunc('month', CURRENT_DATE)::date + n * interval '1 month' AS mes
    FROM generate_series(0, 3) n
), cursos_demo AS (
    SELECT DISTINCT c.id, c.nombre
    FROM public.adm_curso c
    JOIN public.adm_seccion s ON s.curso_id = c.id AND s.activa
    JOIN public.adm_horario h ON h.seccion_id = s.id AND h.activa
    JOIN public.adm_perfil p ON p.id = h.docente_id
    JOIN public.auth_user u ON u.id = p.user_id
    WHERE c.activo AND (c.nombre, u.email) IN (
      ('Matemática','carlos.ramirez@demo.umbral.pe'), ('Física','lucia.fernandez@demo.umbral.pe'),
      ('Química','jorge.salazar@demo.umbral.pe'), ('Comunicación','patricia.huaman@demo.umbral.pe')
    )
), candidatos AS (
    SELECT c.id, c.nombre, fechas.fecha::date AS fecha,
           row_number() OVER (PARTITION BY c.id, m.mes ORDER BY fechas.fecha) AS orden,
           (SELECT count(DISTINCT s.fecha) FROM public.adm_simulacro s
            WHERE s.curso_id = c.id AND s.activa AND s.fecha >= m.mes
              AND s.fecha < m.mes + interval '1 month') AS existentes
    FROM cursos_demo c CROSS JOIN meses m
    CROSS JOIN LATERAL generate_series(m.mes, m.mes + interval '1 month' - interval '1 day', interval '1 day') fechas(fecha)
    WHERE extract(isodow FROM fechas.fecha) = 6
      AND NOT EXISTS (SELECT 1 FROM public.adm_simulacro s
                      WHERE s.curso_id = c.id AND s.fecha = fechas.fecha)
)
INSERT INTO public.adm_simulacro(curso_id, nombre, fecha, activa)
SELECT id, 'Simulacro de ' || nombre, fecha, true
FROM candidatos WHERE orden <= 3 - existentes;
