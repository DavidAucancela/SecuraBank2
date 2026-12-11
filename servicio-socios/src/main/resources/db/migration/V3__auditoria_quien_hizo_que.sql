-- Quién hizo cada operación (claim sub del token, o el usuario a nombre de quien actúa servicio-creditos).
-- NULL en lo anterior a esta migración: no se inventa un autor.
ALTER TABLE socio
    ADD COLUMN creado_por      VARCHAR(50) NULL,
    ADD COLUMN modificado_por  VARCHAR(50) NULL;

ALTER TABLE cuenta_ahorro ADD COLUMN abierta_por VARCHAR(50) NULL;

ALTER TABLE movimiento ADD COLUMN registrado_por VARCHAR(50) NULL;
