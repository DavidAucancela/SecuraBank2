CREATE TABLE usuario (
    id                       BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario                  VARCHAR(50)   NOT NULL,
    nombre                   VARCHAR(120)  NOT NULL,
    email                    VARCHAR(120)  NULL,
    contrasena_hash          VARCHAR(255)  NOT NULL,
    activo                   BOOLEAN       NOT NULL,
    debe_cambiar_contrasena  BOOLEAN       NOT NULL,
    intentos_fallidos        INT           NOT NULL,
    bloqueado_hasta          TIMESTAMP(6)  NULL,
    ultimo_acceso            TIMESTAMP(6)  NULL,
    contrasena_cambiada_en   TIMESTAMP(6)  NULL,
    creado_en                TIMESTAMP(6)  NOT NULL,
    CONSTRAINT uk_usuario_usuario UNIQUE (usuario)
);

CREATE TABLE usuario_rol (
    usuario_id  BIGINT       NOT NULL,
    rol         VARCHAR(20)  NOT NULL,
    PRIMARY KEY (usuario_id, rol),
    CONSTRAINT fk_usuario_rol_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
);

-- Token de renovación. Solo se guarda su hash SHA-256: el valor viaja en una cookie httpOnly.
-- Cada renovación crea un token nuevo en la misma familia (la sesión); reutilizar uno ya usado revoca la familia.
CREATE TABLE sesion_token (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id   BIGINT        NOT NULL,
    familia      VARCHAR(36)   NOT NULL,
    hash         VARCHAR(64)   NOT NULL,
    creado_en    TIMESTAMP(6)  NOT NULL,
    expira_en    TIMESTAMP(6)  NOT NULL,
    usado_en     TIMESTAMP(6)  NULL,
    revocado_en  TIMESTAMP(6)  NULL,
    ip           VARCHAR(45)   NULL,
    agente       VARCHAR(255)  NULL,
    CONSTRAINT uk_sesion_token_hash UNIQUE (hash),
    CONSTRAINT fk_sesion_token_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
);
CREATE INDEX ix_sesion_token_familia ON sesion_token (familia);
CREATE INDEX ix_sesion_token_usuario ON sesion_token (usuario_id, revocado_en);

-- Bitácora de accesos y de cambios a usuarios (solo inserción)
CREATE TABLE evento_acceso (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    fecha    TIMESTAMP(6)  NOT NULL,
    tipo     VARCHAR(40)   NOT NULL,
    usuario  VARCHAR(50)   NULL,
    actor    VARCHAR(50)   NULL,
    ip       VARCHAR(45)   NULL,
    detalle  VARCHAR(255)  NULL
);
CREATE INDEX ix_evento_acceso_fecha ON evento_acceso (fecha);
CREATE INDEX ix_evento_acceso_usuario ON evento_acceso (usuario, fecha);
