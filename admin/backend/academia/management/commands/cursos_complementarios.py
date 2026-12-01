from datetime import time
from os import getenv

from django.contrib.auth import get_user_model
from django.core.management.base import CommandError

from academia.models import Aula, Curso, Horario, Matricula, Perfil, Seccion, Tema

from .cargar_demo import correo


# Los materiales son originales y se guardan con el docente de su propio curso.
MATERIAL = {
    'Biología': (
        ('Célula', '¿Qué estructura controla el paso de sustancias hacia dentro y fuera de la célula?', 'Membrana plasmática', 'Pared celular', 'Nucléolo', 'Ribosoma', 'La membrana plasmática regula de manera selectiva el intercambio con el medio.'),
        ('Organelos', '¿En qué estructura se ensamblan proteínas a partir del ARN mensajero?', 'Ribosoma', 'Lisosoma', 'Vacuola', 'Centríolo', 'Los ribosomas traducen las instrucciones del ARN mensajero.'),
        ('Nutrición vegetal', '¿Qué molécula del aire incorpora la planta para fabricar azúcares?', 'Dióxido de carbono', 'Oxígeno', 'Nitrógeno molecular', 'Argón', 'En la fotosíntesis se incorpora carbono del CO₂.'),
        ('Ecología', 'En una cadena de pasto, conejo y zorro, ¿qué organismo es consumidor primario?', 'Conejo', 'Pasto', 'Zorro', 'Ninguno', 'El conejo se alimenta directamente del productor.'),
        ('División celular', '¿Qué proceso origina dos células con la misma cantidad de cromosomas que la célula inicial?', 'Mitosis', 'Meiosis', 'Fecundación', 'Difusión', 'La mitosis reparte copias equivalentes de los cromosomas.'),
        ('Genética', 'Si A domina sobre a, ¿qué genotipo muestra el rasgo recesivo?', 'aa', 'Aa', 'AA', 'Todos los genotipos', 'El carácter recesivo se manifiesta con dos copias del alelo a.'),
        ('Cuerpo humano', '¿Qué componente de la sangre transporta la mayor parte del oxígeno?', 'Glóbulos rojos', 'Plaquetas', 'Linfa', 'Glóbulos blancos', 'La hemoglobina de los glóbulos rojos se une al oxígeno.'),
        ('Intercambio gaseoso', '¿Dónde se realiza el intercambio de gases entre el aire y la sangre?', 'Alvéolos', 'Laringe', 'Esófago', 'Diafragma', 'Las paredes delgadas de los alvéolos permiten la difusión con los capilares.'),
        ('Homeostasis', '¿Qué respuesta favorece la pérdida de calor al aumentar la temperatura corporal?', 'Sudoración', 'Escalofríos', 'Contracción muscular sostenida', 'Menor flujo sanguíneo a la piel', 'La evaporación del sudor retira calor de la piel.'),
        ('Evolución', '¿Qué proceso favorece la reproducción de organismos con rasgos que ayudan a sobrevivir en su entorno?', 'Selección natural', 'Fotosíntesis', 'Ósmosis', 'Fecundación', 'Con generaciones sucesivas, esos rasgos pueden volverse más frecuentes.'),
        ('Ósmosis', 'Dos medios están separados por una membrana permeable solo al agua. ¿Hacia dónde fluye inicialmente el agua?', 'Hacia el medio con más soluto', 'Hacia el medio con menos soluto', 'Siempre hacia el medio más frío', 'No puede atravesar la membrana', 'El agua se mueve en promedio hacia el lado con mayor concentración de solutos.'),
        ('Biodiversidad', '¿Cómo se llama el conjunto de individuos de una misma especie que comparte área y tiempo?', 'Población', 'Comunidad', 'Bioma', 'Ecosistema', 'Una comunidad agrupa poblaciones de varias especies.'),
    ),
    'Historia': (
        ('Fuentes', '¿Cuál es una fuente primaria para investigar un cabildo colonial?', 'Un acta original del cabildo', 'Una novela publicada hoy', 'Un manual escolar reciente', 'Un podcast moderno', 'Un acta del periodo es un testimonio directo del cabildo.'),
        ('Cronología', '¿Cuál ocurrió antes en el Perú?', 'Proclamación de la independencia', 'Combate del Dos de Mayo', 'Inicio de la Guerra del Pacífico', 'Firma del Tratado de Ancón', 'La independencia se proclamó en 1821 y los demás hechos son posteriores.'),
        ('Culturas andinas', '¿Con qué cultura se asocian los geoglifos de la costa sur peruana?', 'Nasca', 'Chavín', 'Chimú', 'Wari', 'Muchos de los geoglifos están asociados a la tradición Nasca.'),
        ('Mundo andino', '¿Cuál fue el centro político del Tahuantinsuyo?', 'Cusco', 'Cajamarca', 'Chan Chan', 'Quito', 'Desde Cusco partía la organización territorial de los cuatro suyos.'),
        ('Registros', '¿Qué recurso inca utilizaba cuerdas y nudos con fines de registro?', 'Quipu', 'Andén', 'Tambo', 'Ayllu', 'El quipu permitía organizar información como cuentas y censos.'),
        ('Trabajo colonial', '¿Cómo se llama el sistema de trabajo obligatorio que abasteció, entre otras, a las minas de Potosí?', 'Mita colonial', 'Cabildo abierto', 'Real audiencia', 'Reparto de tierras', 'La mita colonial reclutaba trabajadores por turnos de las comunidades.'),
        ('Independencia', '¿Qué batalla de 1824 dio lugar a la capitulación del ejército realista del Perú?', 'Ayacucho', 'Maipú', 'Pichincha', 'Arica', 'La capitulación siguió a la victoria patriota de Ayacucho.'),
        ('República', '¿Qué recurso peruano impulsó grandes ingresos fiscales a mediados del siglo XIX?', 'Guano', 'Caucho', 'Petróleo', 'Anchoveta industrial', 'El guano se exportó como fertilizante y financió al Estado.'),
        ('Industria', '¿Qué cambio caracteriza a la Primera Revolución Industrial?', 'Mecanización de la producción', 'Reemplazo de fábricas por gremios', 'Desaparición de las ciudades', 'Uso extendido de internet', 'La máquina de vapor y la fábrica transformaron el trabajo.'),
        ('Ciudadanía', '¿Qué principio expresa la Declaración de 1789 al afirmar que la ley debe ser igual para todos?', 'Igualdad jurídica', 'Privilegio hereditario', 'Monarquía absoluta', 'Sufragio censitario', 'La igualdad jurídica exige que la ley se aplique sin privilegios de nacimiento.'),
        ('Migración', '¿Qué concepto describe el desplazamiento del campo hacia la ciudad?', 'Migración interna rural-urbana', 'Emigración internacional', 'Transhumancia ganadera', 'Crecimiento vegetativo', 'El cambio de residencia ocurre dentro del mismo país.'),
        ('Interpretación', 'Antes de comparar dos cartas que relatan la misma protesta, ¿qué debes identificar?', 'Autor, destinatario y contexto de cada carta', 'Solo la carta más extensa', 'El número de páginas de cada carta', 'Solo el resultado de la protesta', 'El contexto ayuda a reconocer la perspectiva y el propósito de la fuente.'),
    ),
    'Geografía': (
        ('Coordenadas', '¿Qué medida indica la distancia angular al norte o sur del ecuador?', 'Latitud', 'Longitud', 'Altitud', 'Azimut', 'La latitud toma el ecuador como referencia.'),
        ('Cartografía', 'En un mapa a escala 1:100 000, ¿a cuántos kilómetros equivale 1 cm?', '1 km', '100 km', '10 km', '0,1 km', '100 000 cm equivalen a 1 000 m, es decir, un kilómetro.'),
        ('Relieve', '¿Qué cordillera atraviesa el territorio peruano de norte a sur?', 'Andes', 'Alpes', 'Himalaya', 'Apalaches', 'Los Andes recorren el oeste de América del Sur.'),
        ('Cuencas', '¿En qué océano desemboca la cuenca amazónica?', 'Atlántico', 'Pacífico', 'Índico', 'Ártico', 'El Amazonas fluye hacia la costa atlántica de Sudamérica.'),
        ('Litoral', '¿Cómo se llama la corriente fría que recorre la costa peruana?', 'Corriente de Humboldt', 'Corriente de Kuroshio', 'Corriente del Golfo', 'Corriente de Brasil', 'La corriente de Humboldt favorece el afloramiento de aguas frías ricas en nutrientes.'),
        ('Meteorología', '¿Qué instrumento mide la presión atmosférica?', 'Barómetro', 'Anemómetro', 'Pluviómetro', 'Higrómetro', 'El barómetro mide la presión ejercida por el aire.'),
        ('Demografía', 'Si una provincia de 400 km² tiene 20 000 habitantes, ¿cuál es su densidad?', '50 habitantes por km²', '5 habitantes por km²', '500 habitantes por km²', '80 habitantes por km²', 'Divide 20 000 habitantes por 400 km².'),
        ('Geodinámica', '¿Qué placa se introduce bajo la Sudamericana frente al Perú?', 'Nazca', 'Caribe', 'Euroasiática', 'Norteamericana', 'La subducción de Nazca explica gran parte de la sismicidad peruana.'),
        ('Riesgo', 'Una crecida ocurre en una quebrada deshabitada. ¿Qué aumentaría más la exposición?', 'Construir viviendas en el cauce', 'Medir la lluvia', 'Dibujar la cuenca', 'Colocar un aviso aguas arriba', 'La exposición aumenta al ubicar personas y bienes donde llega el peligro.'),
        ('Clima', '¿Qué evidencia sirve para describir el clima de una ciudad?', 'Series de temperatura y lluvias de varias décadas', 'La lluvia de una tarde', 'La nube que pasó al mediodía', 'El viento de un solo domingo', 'El clima resume condiciones observadas durante periodos largos.'),
        ('Suelo', '¿Qué práctica reduce la erosión en cultivos sobre una pendiente?', 'Cultivar siguiendo curvas de nivel', 'Dejar suelo desnudo', 'Abrir surcos en línea de máxima pendiente', 'Eliminar vegetación contigua', 'Los surcos en curvas de nivel reducen la velocidad del agua.'),
        ('Husos horarios', 'Si se viaja hacia el este a otro huso vecino sin cambio estacional, ¿qué se suele hacer con el reloj?', 'Adelantarlo una hora', 'Atrasarlo una hora', 'Adelantarlo un día siempre', 'Mantener la misma hora siempre', 'Al este se encuentra un huso con hora local adelantada.'),
    ),
    'Economía': (
        ('Escasez', 'Si solo puedes pagar un libro o una entrada y compras el libro, ¿qué representa la entrada descartada?', 'Costo de oportunidad', 'Costo hundido', 'Inflación', 'Déficit fiscal', 'Es la mejor alternativa que sacrificaste al tomar la decisión.'),
        ('Demanda', 'Si aumenta el precio de un bien y todo lo demás se mantiene constante, ¿qué suele ocurrir con la cantidad demandada?', 'Disminuye', 'Aumenta', 'Se convierte en oferta', 'Pasa a ser ingreso', 'La ley de demanda vincula precios más altos con menores cantidades demandadas.'),
        ('Oferta', 'Si se abaratan los insumos para fabricar cuadernos, ¿qué suele ocurrir con su oferta?', 'Aumenta', 'Disminuye', 'Se elimina', 'Se vuelve necesariamente fija', 'Un menor costo permite ofrecer más cuadernos a cada precio.'),
        ('Equilibrio', '¿Qué se cumple en el punto de equilibrio competitivo?', 'Cantidad ofrecida igual a la demandada', 'Precio igual al salario', 'Cantidad vendida igual a cero', 'Demanda igual a impuestos', 'El precio de equilibrio iguala las cantidades que se desean comprar y vender.'),
        ('Inflación', 'Si los precios suben sostenidamente y el ingreso nominal se mantiene, ¿qué sucede con el poder adquisitivo?', 'Disminuye', 'Aumenta', 'Permanece idéntico', 'Se duplica', 'El mismo ingreso alcanza para comprar menos bienes y servicios.'),
        ('Ahorro', 'Si una familia recibe S/ 2 000 y consume S/ 1 700, ¿cuánto puede destinar al ahorro?', 'S/ 300', 'S/ 1 700', 'S/ 2 000', 'S/ 3 700', 'El ahorro es la diferencia entre ingreso y gasto de consumo.'),
        ('Bienes', '¿Cuál es un bien complementario de una impresora de cartuchos?', 'Tinta compatible', 'Otra impresora equivalente', 'Un boleto de autobús', 'Un kilogramo de arroz', 'La impresora y la tinta se usan conjuntamente.'),
        ('Sector productivo', '¿A qué sector corresponde transformar trigo en harina en una planta?', 'Secundario', 'Primario', 'Terciario', 'Doméstico no monetario', 'La industria transforma materias primas en otros productos.'),
        ('Impuestos', '¿Cómo se clasifica el IGV peruano según grava directamente el ingreso o el consumo?', 'Impuesto indirecto al consumo', 'Impuesto directo al patrimonio', 'Subsidio a las exportaciones', 'Contribución a una pensión', 'El IGV se aplica a operaciones de consumo como la venta de bienes.'),
        ('Externalidades', 'Una fábrica contamina un río y los pescadores pierden ingresos. ¿Cómo se clasifica el daño a los pescadores?', 'Externalidad negativa', 'Bien público', 'Interés compuesto', 'Economía de escala', 'El costo de la contaminación recae en terceros ajenos a la transacción.'),
        ('Producción', '¿Qué mide el PBI de un país durante un periodo?', 'Valor de bienes y servicios finales producidos en su territorio', 'Suma de sus billetes impresos', 'Total de salarios de sus ciudadanos en el extranjero', 'Cantidad de bienes intermedios importados', 'El PBI contabiliza producción final dentro del territorio y evita contar insumos dos veces.'),
        ('Comercio', '¿Qué país tiene ventaja comparativa al producir un bien?', 'El que tiene menor costo de oportunidad', 'El que siempre paga más salarios', 'El que tiene más habitantes', 'El que importa menos de todo', 'La ventaja comparativa compara lo que se deja de producir por elegir ese bien.'),
    ),
    'Razonamiento Matemático': (
        ('Patrones', 'Completa la serie 2, 5, 11, 23, …', '47', '46', '35', '49', 'Cada término es el anterior multiplicado por 2, más 1.'),
        ('Proporcionalidad', 'Si 3 cuadernos cuestan S/ 18, ¿cuánto cuestan 8 al mismo precio unitario?', 'S/ 48', 'S/ 45', 'S/ 54', 'S/ 42', 'Cada cuaderno cuesta S/ 6. Multiplica por 8.'),
        ('Conteo', '¿Cuántos equipos distintos de dos personas se pueden formar con cinco personas?', '10', '20', '5', '25', 'Hay 5 × 4 opciones ordenadas, pero cada equipo se cuenta dos veces.'),
        ('Edades', 'Ana tiene 5 años más que Luis. Juntos suman 27 años. ¿Cuántos años tiene Ana?', '16', '11', '17', '13', 'Si Luis tiene x, entonces x + x + 5 = 27. Ana tiene 16.'),
        ('Conjuntos', 'De 30 estudiantes, 18 prefieren lectura, 14 deportes y 6 ambos. ¿Cuántos prefieren al menos uno?', '26', '32', '24', '20', 'Suma los dos grupos y resta los 6 contados dos veces.'),
        ('Probabilidad', 'Se lanzan dos monedas equilibradas. ¿Qué probabilidad hay de obtener exactamente una cara?', '1/2', '1/4', '3/4', '1/8', 'Cara-sello y sello-cara son dos de cuatro resultados equiprobables.'),
        ('Trabajo', 'Dos máquinas iguales completan un pedido en 6 horas. ¿Cuánto tardan tres al mismo ritmo?', '4 horas', '9 horas', '3 horas', '8 horas', 'El pedido requiere 12 horas-máquina. Repartidas entre tres, son cuatro horas.'),
        ('Porcentajes', 'Un precio sube 20 % y luego baja 20 % sobre el nuevo monto. ¿Qué porcentaje del precio original queda?', '96 %', '100 %', '92 %', '104 %', 'Multiplica los factores 1,20 y 0,80 para obtener 0,96.'),
        ('Lógica', 'Todos los integrantes del club tienen credencial. Lucía no tiene credencial. ¿Qué se deduce?', 'Lucía no integra el club', 'Lucía integra el club', 'Nadie tiene credencial', 'Todas las credenciales pertenecen al club', 'Por contraposición, sin credencial no puede pertenecer al club.'),
        ('Promedios', 'El promedio de 10, 14 y un número desconocido es 15. ¿Cuál es el número?', '21', '19', '24', '15', 'La suma debe ser 45. Resta 10 y 14.'),
        ('Residuos', '¿Qué residuo deja 7² al dividirlo entre 5?', '4', '2', '3', '1', '49 = 5 × 9 + 4.'),
        ('Posiciones', 'En una fila, Juan es séptimo desde el inicio y noveno desde el final. ¿Cuántas personas hay?', '15', '16', '17', '14', 'Suma las dos posiciones y resta 1 porque Juan se contó dos veces.'),
    ),
    'Inglés': (
        ('Present simple', 'Completa: “My sister ___ to school every day.”', 'walks', 'walk', 'walking', 'is walk', 'La tercera persona singular del presente simple añade -s.'),
        ('Past simple', 'Completa: “They ___ the museum last week.”', 'visited', 'visit', 'have visit', 'visits', 'Last week señala una acción terminada en el pasado.'),
        ('Future', 'Completa: “Look at those clouds! It ___ rain.”', 'is going to', 'going', 'does', 'has', 'Be going to sirve para predicciones basadas en evidencia presente.'),
        ('Conditionals', 'Completa: “If I have time tomorrow, I ___ you.”', 'will call', 'called', 'would have called', 'am call', 'La primera condicional usa presente en if y will en el resultado.'),
        ('Comparatives', 'Completa: “This route is ___ than the other one.”', 'shorter', 'shortest', 'the shorter', 'more short', 'El comparativo de short es shorter.'),
        ('Quantifiers', 'Completa: “There isn’t ___ water in this bottle.”', 'much', 'many', 'few', 'a few', 'Water es incontable y la oración es negativa.'),
        ('Prepositions', 'Completa: “The lesson starts ___ eight o’clock.”', 'at', 'on', 'in', 'to', 'At precede una hora precisa.'),
        ('Modals', '¿Qué expresión indica prohibición en “Visitors ___ touch the paintings”?', 'must not', 'do not have to', 'may', 'should', 'Must not expresa una prohibición, mientras que do not have to indica ausencia de obligación.'),
        ('Connectors', 'Completa: “___ it was raining, they continued playing.”', 'Although', 'So', 'Therefore', 'Because of', 'Although introduce una concesión seguida de una oración.'),
        ('Passive voice', '¿Cuál conserva el sentido de “The team designed the poster” en voz pasiva?', 'The poster was designed by the team.', 'The poster designed the team.', 'The team was designed by the poster.', 'The poster is designing the team.', 'El nuevo sujeto es the poster y el pasado pasivo es was designed.'),
        ('Reading', '“The library closes at five on Fridays.” ¿A qué hora cierra ese día?', 'At five', 'At four', 'At six', 'At noon', 'El texto indica expresamente at five on Fridays.'),
        ('Reported speech', 'Completa la versión indirecta con retroceso verbal: “I am tired,” Julia said. Julia said she ___ tired.', 'was', 'were', 'has', 'will', 'Am pasa a was tras said cuando se aplica retroceso verbal.'),
    ),
}

DOCENTES = dict(zip(MATERIAL, (
    ('Julia', 'Paredes'), ('Víctor', 'Ramos'), ('Elisa', 'Rivas'),
    ('Daniel', 'León'), ('Mariana', 'Núñez'), ('Mónica', 'Salas'),
), strict=True))


def preparar_cursos_demo():
    alumno_demo = correo('Diego', 'Quispe Mamani')
    ancla = Matricula.objects.filter(
        alumno__user__username=alumno_demo, seccion__curso__nombre='Matemática',
        seccion__curso__ciclo__academia__nombre='Academia Preuniversitaria Umbral', activa=True,
    ).select_related('seccion__curso__ciclo').first()
    if ancla is None:
        raise CommandError('Carga primero la academia de demostración con cargar_demo.')
    ciclo = ancla.seccion.curso.ciclo
    secciones_base = {
        s.nombre: s for s in Seccion.objects.filter(curso=ancla.seccion.curso, nombre__in=['A', 'B'], activa=True)
    }
    if set(secciones_base) != {'A', 'B'} or any(s.aula_id is None for s in secciones_base.values()):
        raise CommandError('Faltan las aulas de los turnos de la academia demo.')

    clave_demo = getenv('UMBRAL_DEMO_PASSWORD')
    for i, (nombre_curso, (nombre, apellido)) in enumerate(DOCENTES.items()):
        usuario, creado = get_user_model().objects.get_or_create(
            username=correo(nombre, apellido),
            defaults={'email': correo(nombre, apellido), 'first_name': nombre, 'last_name': apellido},
        )
        docente, _ = Perfil.objects.get_or_create(
            user=usuario, defaults={'rol': Perfil.Rol.DOCENTE, 'sede': secciones_base['A'].aula.sede},
        )
        if clave_demo and (creado or not usuario.has_usable_password()) and docente.rol == Perfil.Rol.DOCENTE:
            usuario.set_password(clave_demo)
            usuario.save(update_fields=['password'])
        elif creado:
            usuario.set_unusable_password()
            usuario.save(update_fields=['password'])
        curso, _ = Curso.objects.get_or_create(ciclo=ciclo, nombre=nombre_curso)
        for tema, *_ in MATERIAL[nombre_curso]:
            Tema.objects.get_or_create(curso=curso, nombre=tema)
        for turno, base in secciones_base.items():
            seccion, _ = Seccion.objects.get_or_create(
                curso=curso, nombre=turno, defaults={'aula': base.aula, 'cupo': base.cupo},
            )
            hora = (8 if turno == 'A' else 15) + (i % 2) * 2
            Horario.objects.get_or_create(
                seccion=seccion, docente=docente, aula=base.aula, dia_semana=4 + i // 2,
                hora_inicio=time(hora), defaults={'hora_fin': time(hora + 1, 30)},
            )
            alumnos = base.matriculas.filter(activa=True, alumno__user__username__endswith='@demo.umbral.pe')
            for alumno_id in alumnos.values_list('alumno_id', flat=True):
                Matricula.objects.get_or_create(alumno_id=alumno_id, seccion=seccion)
        yield nombre_curso, docente.pk
