-- Solo demo: asistencia de los últimos días para alumno.demo (perfil 2), para ver porcentajes y listas.
INSERT INTO adm_asistencia (id, alumno_id, fecha, estado, hora_registro) VALUES
 (1, 2, DATEADD('DAY', -1, CURRENT_DATE), 'PRESENTE',  TIME '08:55:00'),
 (2, 2, DATEADD('DAY', -2, CURRENT_DATE), 'PRESENTE',  TIME '08:58:00'),
 (3, 2, DATEADD('DAY', -3, CURRENT_DATE), 'TARDANZA',  TIME '09:20:00'),
 (4, 2, DATEADD('DAY', -4, CURRENT_DATE), 'PRESENTE',  TIME '08:50:00'),
 (5, 2, DATEADD('DAY', -5, CURRENT_DATE), 'FALTA',     NULL),
 (6, 2, DATEADD('DAY', -6, CURRENT_DATE), 'PRESENTE',  TIME '08:57:00');
