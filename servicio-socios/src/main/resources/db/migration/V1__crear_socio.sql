CREATE TABLE socio (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    cedula              VARCHAR(10)    NOT NULL,
    nombres             VARCHAR(100)   NOT NULL,
    apellidos           VARCHAR(100)   NOT NULL,
    email               VARCHAR(150),
    telefono            VARCHAR(20),
    ingresos_mensuales  DECIMAL(12,2)  NOT NULL,
    fecha_ingreso       DATE           NOT NULL,
    estado              VARCHAR(20)    NOT NULL,
    creado_en           TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_socio_cedula UNIQUE (cedula)
);
