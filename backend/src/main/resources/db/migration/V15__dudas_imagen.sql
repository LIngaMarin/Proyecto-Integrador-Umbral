-- HU 59: foto del ejercicio adjunta a la duda; solo la leen el alumno y el docente del grupo.
CREATE TABLE dudas_imagen (
    duda_id BIGINT PRIMARY KEY REFERENCES dudas(id),
    tipo VARCHAR(30) NOT NULL,
    datos BYTEA NOT NULL
);
