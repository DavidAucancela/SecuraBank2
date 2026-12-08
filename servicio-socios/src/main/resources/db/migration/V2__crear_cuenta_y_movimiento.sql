CREATE TABLE cuenta_ahorro (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    numero_cuenta   VARCHAR(10),
    socio_id        BIGINT         NOT NULL,
    saldo           DECIMAL(14,2)  NOT NULL DEFAULT 0,
    estado          VARCHAR(20)    NOT NULL,
    fecha_apertura  DATE           NOT NULL,
    creado_en       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cuenta_numero UNIQUE (numero_cuenta),
    CONSTRAINT fk_cuenta_socio FOREIGN KEY (socio_id) REFERENCES socio (id),
    CONSTRAINT ck_cuenta_saldo CHECK (saldo >= 0)
);

CREATE TABLE movimiento (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    cuenta_id         BIGINT         NOT NULL,
    tipo              VARCHAR(30)    NOT NULL,
    monto             DECIMAL(14,2)  NOT NULL,
    saldo_resultante  DECIMAL(14,2)  NOT NULL,
    transaccion_id    VARCHAR(64)    NOT NULL,
    descripcion       VARCHAR(255),
    reversado         BOOLEAN        NOT NULL DEFAULT FALSE,
    fecha             TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_movimiento_transaccion UNIQUE (transaccion_id),
    CONSTRAINT fk_movimiento_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuenta_ahorro (id),
    CONSTRAINT ck_movimiento_monto CHECK (monto > 0)
);

CREATE INDEX ix_movimiento_cuenta_fecha ON movimiento (cuenta_id, fecha);
