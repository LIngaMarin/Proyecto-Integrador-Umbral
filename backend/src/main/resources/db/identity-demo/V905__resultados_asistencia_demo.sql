-- Solo test/demo: tablas de Django que leen el comparativo, la asistencia y los alumnos por sección.
CREATE TABLE adm_resultado (id BIGINT PRIMARY KEY, simulacro_id BIGINT REFERENCES adm_simulacro(id),
    matricula_id BIGINT REFERENCES adm_matricula(id), puntaje DECIMAL(4,2) NOT NULL);
CREATE TABLE adm_asistencia (id BIGINT PRIMARY KEY, alumno_id BIGINT REFERENCES adm_perfil(id),
    fecha DATE NOT NULL, estado VARCHAR(10) NOT NULL, hora_registro TIME);
INSERT INTO adm_resultado VALUES (1, 1, 1, 14.50);
