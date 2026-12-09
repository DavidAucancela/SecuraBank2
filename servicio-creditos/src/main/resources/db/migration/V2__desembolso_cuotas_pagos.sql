ALTER TABLE credito ADD COLUMN fecha_desembolso DATE NULL;

CREATE TABLE cuota (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    credito_id         BIGINT         NOT NULL,
    numero             INT            NOT NULL,
    fecha_vencimiento  DATE           NOT NULL,
    capital            DECIMAL(14,2)  NOT NULL,
    interes            DECIMAL(14,2)  NOT NULL,
    total              DECIMAL(14,2)  NOT NULL,
    saldo_capital      DECIMAL(14,2)  NOT NULL,
    estado             VARCHAR(20)    NOT NULL,
    fecha_pago         TIMESTAMP      NULL,
    CONSTRAINT uk_cuota_credito_numero UNIQUE (credito_id, numero),
    CONSTRAINT fk_cuota_credito FOREIGN KEY (credito_id) REFERENCES credito (id)
);

-- Cada intento de pago es un registro de la saga: PENDIENTE → CONFIRMADO | FALLIDO | REVERSADO
CREATE TABLE pago (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    credito_id         BIGINT         NOT NULL,
    cuota_id           BIGINT         NOT NULL,
    transaccion_id     VARCHAR(50)    NOT NULL,
    monto              DECIMAL(14,2)  NOT NULL,
    estado             VARCHAR(20)    NOT NULL,
    detalle            VARCHAR(255),
    creado_en          TIMESTAMP      NOT NULL,
    actualizado_en     TIMESTAMP      NOT NULL,
    CONSTRAINT uk_pago_transaccion UNIQUE (transaccion_id),
    CONSTRAINT fk_pago_credito FOREIGN KEY (credito_id) REFERENCES credito (id),
    CONSTRAINT fk_pago_cuota FOREIGN KEY (cuota_id) REFERENCES cuota (id)
);

CREATE INDEX ix_pago_estado_creado ON pago (estado, creado_en);
