"""Carga ejercicios de admisión para los docentes y cursos de la academia demo."""
import json
from collections import namedtuple
from pathlib import Path

from django.apps import apps
from django.core.management.base import BaseCommand, CommandError
from django.db import transaction

from academia.models import Horario, Perfil

from .cursos_complementarios import MATERIAL, preparar_cursos_demo

Ejercicio = namedtuple('Ejercicio', 'nivel tema enunciado respuesta distractores solucion')
NIVELES = ('FACIL', 'INTERMEDIO', 'DIFICIL')
DOCENTES_DEMO = {
    'Matemática': 'carlos.ramirez@demo.umbral.pe',
    'Física': 'lucia.fernandez@demo.umbral.pe',
    'Química': 'jorge.salazar@demo.umbral.pe',
    'Comunicación': 'patricia.huaman@demo.umbral.pe',
}


def numero(nivel, tema, texto, respuesta, solucion, pasos):
    distractores = tuple(str(respuesta + paso) for paso in pasos)
    return Ejercicio(nivel, tema, texto, str(respuesta), distractores, solucion)


def matematica(nivel, n):
    a, b = n + 5, n % 7 + 3
    if nivel == 'FACIL':
        return (
            numero(nivel, 'Álgebra', f'¿Qué valor de x satisface {b}x + 7 = {b*a+7}?',
                   a, f'Resta 7 en ambos lados y divide entre {b}.', (-1, 1, b)),
            numero(nivel, 'Geometría', f'Un triángulo tiene {2*a} cm de base y {b} cm de altura. ¿Cuál es su área en cm²?',
                   a*b, f'Usa base por altura entre dos: {2*a} × {b} ÷ 2.', (-b, b, a*b)),
        )
    if nivel == 'INTERMEDIO':
        return (
            numero(nivel, 'Aritmética', f'Una mochila cuesta S/ {10*a}. Si aplican un descuento del {10*b} %, ¿cuánto se paga en soles?',
                   a*(10-b), f'El precio final es el {100-10*b} % de S/ {10*a}.', (-a, a, 2*a)),
            numero(nivel, 'Sucesiones', f'La sucesión aritmética comienza en {a} y aumenta {b} en cada paso. ¿Cuál es el término 12?',
                   a+11*b, f'Del primer término al duodécimo hay 11 saltos de {b}.', (-b, b, 2*b)),
        )
    return (
        numero(nivel, 'Álgebra', f'Si x + y = {a+b} y xy = {a*b}, ¿cuánto vale x² + y²?',
               a*a+b*b, f'Expande (x + y)² y resta 2xy: {a+b}² − 2 × {a*b}.', (-b, a*b, 2*a*b)),
        numero(nivel, 'Geometría analítica', f'¿Cuál es el cuadrado de la distancia entre (−{a}, {b}) y ({a}, {3*b})?',
               4*(a*a+b*b), f'Las diferencias son {2*a} y {2*b}. Suma sus cuadrados.', (-4*b*b, -2*b*b, 4*b*b)),
    )


def fisica(nivel, n):
    v, t = n + 4, n % 7 + 3
    if nivel == 'FACIL':
        return (
            numero(nivel, 'Cinemática', f'Un corredor mantiene {v} m/s durante {t} s. ¿Qué distancia recorre en metros?',
                   v*t, 'En movimiento uniforme, distancia = rapidez × tiempo.', (-v, v, 2*v)),
            numero(nivel, 'Dinámica', f'Una caja de {v} kg acelera a {t} m/s². ¿Qué fuerza neta actúa en newtons?',
                   v*t, 'Aplica la segunda ley de Newton: F = m × a.', (-t, t, 2*t)),
        )
    if nivel == 'INTERMEDIO':
        return (
            numero(nivel, 'Cinemática', f'Un tren sale del reposo con aceleración constante de {2*v} m/s² durante {t} s. ¿Cuántos metros avanza?',
                   v*t*t, 'Usa el desplazamiento desde el reposo: a × t² ÷ 2.', (-v*t, v*t, v*t*t)),
            numero(nivel, 'Energía', f'Una esfera de {2*t} kg se mueve a {v} m/s. ¿Cuál es su energía cinética en julios?',
                   t*v*v, 'Ec = masa × rapidez² ÷ 2.', (-t*v, t*v, t*v*v)),
        )
    return (
        numero(nivel, 'Trabajo y energía', f'Una fuerza horizontal de {v+3} N empuja una caja {t} m. La fricción se opone con 3 N. ¿Cuál es el trabajo neto en julios?',
               v*t, f'Resta la fricción a la fuerza aplicada y multiplica por {t} m.', (-t, 3*t, 6*t)),
        numero(nivel, 'Electricidad', f'Dos resistores de {2*v} Ω y {2*t} Ω están en serie. La corriente es {t} A. ¿Cuál es la potencia total en vatios?',
               2*(v+t)*t*t, 'En serie se suman las resistencias. Luego aplica P = I²R.', (-2*v*t*t, -2*t*t*t, 2*v*t*t)),
    )


def quimica(nivel, n):
    a, b = n + 2, n % 7 + 3
    if nivel == 'FACIL':
        return (
            numero(nivel, 'Estructura atómica', f'Un átomo tiene número másico {a+b+5} y {b+5} protones. ¿Cuántos neutrones tiene?',
                   a, 'El número másico suma protones y neutrones.', (-1, b, b+5)),
            numero(nivel, 'Cantidad de sustancia', f'Si la masa molar del agua es 18 g/mol, ¿cuántos gramos pesan {a} moles?',
                   18*a, 'Multiplica la cantidad de moles por 18 g/mol.', (-18, 18, 36)),
        )
    if nivel == 'INTERMEDIO':
        return (
            numero(nivel, 'Soluciones', f'Se disuelven {a} g de sal en {a*(b-1)} g de agua. ¿Cuántos gramos de sal hay por cada {10*b} g de solución?',
                   10, f'La solución tiene masa {a*b} g. La fracción en masa de sal es 1/{b}.', (-b, b, 2*b)),
            numero(nivel, 'Estequiometría', f'Según 2H₂ + O₂ → 2H₂O, se consumen {2*a} moles de H₂ y hay exceso de oxígeno. ¿Qué masa de agua se forma en gramos? Usa 18 g/mol.',
                   36*a, f'Se producen {2*a} moles de agua. Multiplica por 18 g/mol.', (-18*a, 18*a, 36*a)),
        )
    return (
        numero(nivel, 'Reactivo limitante', f'Para 2CO + O₂ → 2CO₂, se mezclan {2*(a+b)} moles de CO con {a} moles de O₂. ¿Cuántos moles de CO quedan sin reaccionar?',
               2*b, f'Los {a} moles de oxígeno consumen {2*a} moles de CO. Resta del CO inicial.', (-b, b, 2*a)),
        numero(nivel, 'Diluciones', f'Tienes {50*a} mL de una solución de {b} mol/L. Al diluirla a 1 mol/L, ¿qué volumen final obtienes en mL?',
               50*a*b, 'El soluto se conserva: concentración inicial × volumen inicial = concentración final × volumen final.', (-50*a, 50*a, 100*a)),
    )


def banco():
    for curso, generar in (('Matemática', matematica), ('Física', fisica), ('Química', quimica)):
        yield curso, [
            ejercicio for nivel in NIVELES for n in range(1, 121) for ejercicio in generar(nivel, n)
        ] + preguntas_conceptuales(curso)
    archivo = Path(apps.get_app_config('campus_data').path) / 'comunicacion_admision.json'
    with archivo.open(encoding='utf-8') as origen:
        filas = json.load(origen)
    yield 'Comunicación', [
        Ejercicio(nivel, habilidad, texto, respuesta, opciones, explicacion)
        for nivel, habilidad, texto, respuesta, *opciones, explicacion in filas
    ] + list(lecturas())


def lecturas():
    temas = (
        ('La biblioteca', 'el préstamo de libros'),
        ('El museo', 'los recorridos guiados'),
        ('El centro cultural', 'los talleres de pintura'),
        ('La academia', 'las asesorías de estudio'),
        ('La municipalidad', 'las actividades deportivas'),
        ('El archivo', 'las consultas de documentos'),
        ('El teatro', 'los ensayos abiertos'),
        ('La asociación vecinal', 'las charlas sobre el barrio'),
    )
    for lugar, servicio in temas:
        for semana in range(1, 13):
            inicio = 8 + semana
            final = inicio + 2 + semana % 4
            texto = (
                f'{lugar} amplió el horario para {servicio}. La semana {semana} registró '
                f'{inicio} visitas antes del cambio y {final} después. Durante el mismo periodo también '
                'difundió un nuevo boletín. El informe reconoce que se desconoce a cuántas personas llegó el boletín.'
            )
            yield Ejercicio(
                'FACIL', 'Comprensión literal', f'{texto}\n\n¿Cuántas visitas registró después del cambio?',
                str(final), (str(inicio), str(final + 1), str(inicio - 1)),
                'La cifra posterior al cambio se indica directamente en el texto.',
            )
            yield Ejercicio(
                'INTERMEDIO', 'Inferencia', f'{texto}\n\n¿Qué conclusión está respaldada por el informe?',
                'Se registraron más visitas tras dos cambios simultáneos.',
                ('El boletín llegó a todos los visitantes.', 'El horario explica por sí solo el aumento.',
                 'La ampliación redujo la asistencia.'),
                'El informe registra el aumento y dos cambios simultáneos. No atribuye el efecto a una sola causa.',
            )
            yield Ejercicio(
                'DIFICIL', 'Lectura crítica', f'{texto}\n\n¿Qué comparación permitiría evaluar mejor el efecto del horario?',
                'Comparar horarios distintos manteniendo igual la difusión del boletín.',
                ('Comparar el diseño de dos boletines sin medir visitas.',
                 'Medir la cantidad de personal al final del periodo.',
                 'Registrar otra vez las cifras sin distinguir los horarios.'),
                'Mantener constante la difusión ayuda a separar su efecto del efecto atribuible al horario.',
            )


def preguntas_conceptuales(curso):
    material = {
        'Química': (
            ('FACIL', 'Separación de mezclas', 'En una muestra hay arena insoluble y agua. ¿Qué método permite recuperar la arena?', 'Filtración', 'Evaporación del sólido', 'Destilación fraccionada', 'Cromatografía de papel', 'La arena queda retenida en el filtro y el agua lo atraviesa.'),
            ('FACIL', 'Cambios de estado', 'En un vaso frío aparecen gotas en la superficie exterior. ¿Qué proceso explica las gotas?', 'Condensación del vapor de agua', 'Fusión del vidrio', 'Sublimación del agua', 'Ebullición del aire', 'El vapor de agua del aire se enfría y pasa a líquido.'),
            ('FACIL', 'Enlace químico', '¿Cuál de estas sustancias está formada principalmente por iones?', 'Cloruro de sodio', 'Oxígeno molecular', 'Metano', 'Nitrógeno molecular', 'El cloruro de sodio contiene cationes de sodio y aniones de cloro.'),
            ('FACIL', 'Propiedades de la materia', 'Se divide un bloque de cobre en dos trozos. ¿Qué propiedad del cobre se conserva?', 'Densidad', 'Masa de cada trozo', 'Volumen de cada trozo', 'Cantidad de materia de cada trozo', 'La densidad es una propiedad intensiva.'),
            ('FACIL', 'Isótopos', 'Dos átomos de carbono tienen distinto número másico. ¿Qué cantidad coincide en ambos?', 'Número de protones', 'Número de neutrones', 'Número de nucleones', 'Masa atómica individual', 'El número de protones identifica al elemento.'),
            ('FACIL', 'Ácidos y bases', 'Una disolución acuosa tiene pH de 3. ¿Cómo se clasifica?', 'Ácida', 'Neutra', 'Básica', 'Saturada', 'Un pH inferior a 7 indica acidez en condiciones habituales.'),
            ('FACIL', 'Evidencia química', '¿En cuál de estos procesos se forman sustancias diferentes?', 'Oxidación del hierro', 'Corte de papel', 'Fusión del hielo', 'Compresión de aire', 'El hierro reacciona con el oxígeno y se forman óxidos.'),
            ('FACIL', 'Solubilidad', 'Al preparar una bebida queda azúcar sólida en el fondo, aun después de agitar. ¿Cómo se describe la disolución, si ya está en equilibrio?', 'Saturada', 'Diluida sin límite', 'Gaseosa', 'Químicamente pura', 'A esa temperatura se alcanzó el máximo de azúcar disuelta.'),
            ('FACIL', 'Periodicidad', '¿Qué tienen en común los elementos de un mismo periodo de la tabla periódica?', 'El número de niveles electrónicos ocupados', 'La misma masa atómica', 'El mismo número de electrones de valencia', 'La misma electronegatividad', 'El periodo indica el nivel principal más alto ocupado en el estado fundamental.'),
            ('FACIL', 'Conservación de la masa', 'Una reacción produce gas dentro de un frasco hermético. ¿Qué ocurre con la masa total del frasco y su contenido?', 'Se conserva', 'Aumenta por el gas', 'Disminuye por el gas', 'Se anula', 'El gas permanece dentro del sistema cerrado.'),
            ('INTERMEDIO', 'Dilución y pH', 'Se agrega agua pura a una disolución ácida diluida. ¿Cómo cambia el pH al acercarse a la neutralidad?', 'Aumenta', 'Disminuye', 'Se hace negativo', 'Permanece necesariamente igual', 'La dilución reduce la concentración de iones hidronio.'),
            ('INTERMEDIO', 'Polaridad', 'El agua y el aceite forman dos fases, aunque se mezclen al agitar. ¿Qué explica mejor este comportamiento?', 'La diferencia de polaridad', 'La diferencia de temperatura de ebullición', 'La creación de un gas', 'La conservación de la masa', 'El agua polar interactúa poco con las moléculas apolares del aceite.'),
            ('INTERMEDIO', 'Redox', 'En una reacción, un átomo pierde dos electrones. ¿Qué proceso sufrió?', 'Oxidación', 'Reducción', 'Neutralización', 'Condensación', 'Oxidarse significa perder electrones.'),
            ('DIFICIL', 'Equilibrio químico', 'En una reacción reversible exotérmica, ¿qué efecto tiene elevar la temperatura a presión constante sobre la posición de equilibrio?', 'Favorece el sentido endotérmico', 'Favorece el sentido exotérmico', 'Detiene ambas reacciones', 'Aumenta la concentración de todos los gases por igual', 'El sistema favorece el sentido que consume el calor añadido.'),
            ('DIFICIL', 'Presión de vapor', 'Dos líquidos tienen la misma temperatura. El líquido A posee fuerzas intermoleculares más intensas. ¿Qué se espera de su presión de vapor respecto de B?', 'Será menor', 'Será mayor', 'Será siempre exactamente igual', 'Será cero para ambos', 'Menos moléculas de A escapan a la fase gaseosa a esa temperatura.'),
        ),
        'Matemática': (
            ('FACIL', 'Proporciones', 'En un plano a escala 1:200, un pasillo mide 3 cm. ¿Cuántos metros mide en realidad?', '6', '0,6', '60', '600', 'Multiplica 3 cm por 200 y convierte 600 cm a metros.'),
            ('FACIL', 'Probabilidad', 'Hay tres fichas amarillas y cinco azules en una bolsa. Al extraer una ficha al azar, ¿qué probabilidad hay de que sea amarilla?', '3/8', '5/8', '3/5', '1/3', 'Tres de las ocho fichas cumplen la condición.'),
            ('INTERMEDIO', 'Estadística', 'Cuatro notas son 10, 12, 14 y 16. Tras añadir una quinta nota, el promedio es 14. ¿Cuál fue la quinta nota?', '18', '17', '14', '16', 'La suma buscada es 70 y las primeras cuatro notas suman 52.'),
            ('DIFICIL', 'Conteo', '¿Cuántos códigos de tres dígitos distintos se pueden formar con 0, 1, 2 y 3, si el primer dígito no puede ser cero?', '18', '24', '12', '27', 'Hay 3 opciones iniciales, luego 3 y finalmente 2.'),
        ),
        'Física': (
            ('FACIL', 'Energía', 'Una pelota rueda y se detiene por rozamiento. ¿En qué forma aparece principalmente la energía cinética que pierde?', 'Energía térmica', 'Energía luminosa', 'Energía nuclear', 'Energía eléctrica', 'El rozamiento calienta las superficies y transforma parte de la energía mecánica.'),
            ('FACIL', 'Flotación', 'Un bloque flota en agua en reposo. ¿Cómo se compara el empuje con el peso del bloque?', 'Son iguales en magnitud', 'El empuje es siempre mayor', 'El peso es siempre mayor', 'El empuje es nulo', 'La fuerza neta vertical es cero porque el bloque está en equilibrio.'),
            ('INTERMEDIO', 'Ondas', 'Una onda tiene frecuencia 5 Hz y longitud de onda 2 m. ¿Cuál es su rapidez en m/s?', '10', '2,5', '7', '0,4', 'La rapidez es el producto de la frecuencia por la longitud de onda.'),
            ('DIFICIL', 'Óptica', 'Un objeto está a 30 cm de una lente convergente de distancia focal 10 cm. ¿A cuántos centímetros de la lente se forma la imagen real?', '15', '20', '30', '40', 'Aplica 1/10 = 1/30 + 1/d y despeja d = 15 cm.'),
        ),
    }
    return [
        Ejercicio(nivel, tema, pregunta, respuesta, (a, b, c), explicacion)
        for nivel, tema, pregunta, respuesta, a, b, c, explicacion in material[curso]
    ]


class Command(BaseCommand):
    help = 'Carga el banco complementario de admisión para la academia demo en MariaDB.'

    @transaction.atomic
    def handle(self, *args, **options):
        if not apps.is_installed('campus_data'):
            raise CommandError('Este comando requiere DB_ENGINE=mariadb.')
        from campus_data.models import Pregunta, PreguntaOpcion, Solucionario

        bancos = [
            (curso, Perfil.objects.get(user__username=DOCENTES_DEMO[curso], rol=Perfil.Rol.DOCENTE).pk, ejercicios)
            for curso, ejercicios in banco()
        ]
        bancos.extend((curso, docente_id, ejercicios_complementarios(curso))
                      for curso, docente_id in preparar_cursos_demo())
        nuevos = 0
        for curso, docente_id, ejercicios in bancos:
            docente = Perfil.objects.select_for_update().get(pk=docente_id, rol=Perfil.Rol.DOCENTE, user__is_active=True)
            if not Horario.objects.filter(docente=docente, seccion__curso__nombre=curso, activa=True).exists():
                raise CommandError(f'El docente de {curso} no tiene horario activo.')
            existentes = set(Pregunta.objects.filter(docente_id=docente.pk).values_list('enunciado', flat=True))
            for nivel, tema, texto, respuesta, distractores, solucion in ejercicios:
                if texto in existentes:
                    continue
                opciones = list(dict.fromkeys((respuesta, *distractores)))
                if len(opciones) != 4 or any(len(opcion) > 255 for opcion in opciones):
                    raise CommandError(f'Alternativas inválidas en {curso}/{tema}: {texto}')
                pregunta = Pregunta.objects.create(
                    docente_id=docente.pk, dificultad=nivel, tema=tema, enunciado=texto,
                    respuesta_correcta=respuesta, estado='APROBADA',
                )
                PreguntaOpcion.objects.bulk_create([
                    PreguntaOpcion(pregunta=pregunta, opciones=opcion) for opcion in opciones
                ])
                Solucionario.objects.create(pregunta=pregunta, paso_a_paso=solucion, estado='APROBADO')
                existentes.add(texto)
                nuevos += 1
        self.stdout.write(self.style.SUCCESS(f'Preguntas nuevas: {nuevos}.'))


def ejercicios_complementarios(curso):
    for tema, pregunta, correcta, a, b, c, explicacion in MATERIAL[curso]:
        yield Ejercicio('FACIL', tema, pregunta, correcta, (a, b, c), explicacion)
        yield Ejercicio('INTERMEDIO', tema,
                        f'{pregunta}\n\nUn estudiante propone «{a}». Evalúa su respuesta y elige la alternativa que corresponde.',
                        correcta, (a, b, c), explicacion)
        razones_erroneas = (f'«{a}» es la opción adecuada.', f'«{b}» responde al caso.', f'«{c}» explica el resultado.')
        yield Ejercicio('DIFICIL', tema, f'{pregunta}\n\nElige la justificación que resuelve el caso.',
                        explicacion, razones_erroneas, explicacion)
