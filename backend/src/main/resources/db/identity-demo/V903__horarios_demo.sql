-- Replica únicamente las columnas administrativas que consulta Android en demo y pruebas.
ALTER TABLE auth_user ADD COLUMN first_name VARCHAR(150) DEFAULT '' NOT NULL;
ALTER TABLE auth_user ADD COLUMN last_name VARCHAR(150) DEFAULT '' NOT NULL;

CREATE TABLE adm_curso (id BIGINT PRIMARY KEY, nombre VARCHAR(150) NOT NULL, activo BOOLEAN NOT NULL);
CREATE TABLE adm_sede (id BIGINT PRIMARY KEY, nombre VARCHAR(150) NOT NULL, activa BOOLEAN NOT NULL);
CREATE TABLE adm_aula (id BIGINT PRIMARY KEY, sede_id BIGINT NOT NULL REFERENCES adm_sede(id),
    nombre VARCHAR(100) NOT NULL, activa BOOLEAN NOT NULL);
INSERT INTO adm_curso VALUES (1, 'Matemática', true), (2, 'Física', true);
INSERT INTO adm_sede VALUES (1, 'Sede demo', true);
INSERT INTO adm_aula VALUES (1, 1, 'Aula demo', true);

ALTER TABLE adm_horario ADD COLUMN aula_id BIGINT REFERENCES adm_aula(id);
ALTER TABLE adm_horario ADD COLUMN dia_semana SMALLINT;
ALTER TABLE adm_horario ADD COLUMN hora_inicio TIME;
ALTER TABLE adm_horario ADD COLUMN hora_fin TIME;
UPDATE adm_horario SET aula_id=1, dia_semana=0, hora_inicio=TIME '09:00:00', hora_fin=TIME '10:00:00';
