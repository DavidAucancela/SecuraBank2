CREATE TABLE producto_credito (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo        VARCHAR(30)    NOT NULL,
    nombre        VARCHAR(100)   NOT NULL,
    tasa_anual    DECIMAL(7,4)   NOT NULL,   -- porcentaje nominal anual, p. ej. 16.7700
    monto_minimo  DECIMAL(14,2)  NOT NULL,
    monto_maximo  DECIMAL(14,2)  NOT NULL,
    plazo_minimo  INT            NOT NULL,   -- meses
    plazo_maximo  INT            NOT NULL,
    activo        BOOLEAN        NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_producto_codigo UNIQUE (codigo),
    CONSTRAINT ck_producto_montos CHECK (monto_minimo > 0 AND monto_maximo >= monto_minimo),
    CONSTRAINT ck_producto_plazos CHECK (plazo_minimo > 0 AND plazo_maximo >= plazo_minimo)
);

-- Tasas de referencia por segmento (ajustar a las tasas máximas vigentes del BCE)
INSERT INTO producto_credito (codigo, nombre, tasa_anual, monto_minimo, monto_maximo, plazo_minimo, plazo_maximo) VALUES
    ('CONSUMO',      'Crédito de consumo',        16.7700, 500.00, 30000.00, 3, 60),
    ('MICROCREDITO', 'Microcrédito minorista',    28.5000, 300.00,  5000.00, 3, 36);

CREATE TABLE credito (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    socio_id           BIGINT         NOT NULL,   -- referencia a otro servicio: sin FK
    cuenta_id          BIGINT         NOT NULL,   -- cuenta de ahorro para desembolso y débito
    producto_id        BIGINT         NOT NULL,
    monto              DECIMAL(14,2)  NOT NULL,
    tasa_anual         DECIMAL(7,4)   NOT NULL,   -- copiada del producto al solicitar
    plazo_meses        INT            NOT NULL,
    metodo             VARCHAR(10)    NOT NULL,
    cuota_maxima       DECIMAL(14,2)  NOT NULL,
    estado             VARCHAR(20)    NOT NULL,
    motivo_rechazo     VARCHAR(255),
    fecha_solicitud    TIMESTAMP      NOT NULL,
    fecha_resolucion   TIMESTAMP      NULL,
    version            BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT fk_credito_producto FOREIGN KEY (producto_id) REFERENCES producto_credito (id)
);

CREATE INDEX ix_credito_socio ON credito (socio_id);
CREATE INDEX ix_credito_estado ON credito (estado);

CREATE TABLE credito_evaluacion (
    credito_id  BIGINT        NOT NULL,
    orden       INT           NOT NULL,
    regla       VARCHAR(40)   NOT NULL,
    cumple      BOOLEAN       NOT NULL,
    detalle     VARCHAR(255)  NOT NULL,
    PRIMARY KEY (credito_id, orden),
    CONSTRAINT fk_evaluacion_credito FOREIGN KEY (credito_id) REFERENCES credito (id) ON DELETE CASCADE
);
