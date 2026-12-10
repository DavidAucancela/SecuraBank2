-- Quién hizo cada operación (claim sub del token). NULL en lo anterior a esta migración: no se inventa un autor.
ALTER TABLE credito
    ADD COLUMN solicitado_por   VARCHAR(50) NULL,
    ADD COLUMN resuelto_por     VARCHAR(50) NULL,
    ADD COLUMN desembolsado_por VARCHAR(50) NULL;

ALTER TABLE pago ADD COLUMN registrado_por VARCHAR(50) NULL;
