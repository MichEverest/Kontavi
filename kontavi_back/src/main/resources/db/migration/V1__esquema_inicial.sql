CREATE TABLE wallet (
    id                    UUID PRIMARY KEY,
    usuario_id            VARCHAR(64)  NOT NULL,
    red                   VARCHAR(16)  NOT NULL,
    direccion             VARCHAR(64)  NOT NULL,
    alias                 VARCHAR(80),
    creada_en             TIMESTAMPTZ  NOT NULL,
    ultima_sincronizacion TIMESTAMPTZ,
    ultima_firma          VARCHAR(128),
    CONSTRAINT uq_wallet_usuario_direccion UNIQUE (usuario_id, direccion)
);

CREATE TABLE transaccion (
    id                UUID PRIMARY KEY,
    usuario_id        VARCHAR(64)     NOT NULL,
    origen            VARCHAR(24)     NOT NULL,
    id_externo        VARCHAR(160)    NOT NULL,
    fecha             TIMESTAMPTZ     NOT NULL,
    tipo              VARCHAR(16)     NOT NULL,
    activo_entrada    VARCHAR(64),
    cantidad_entrada  NUMERIC(38, 18),
    activo_salida     VARCHAR(64),
    cantidad_salida   NUMERIC(38, 18),
    activo_comision   VARCHAR(64),
    cantidad_comision NUMERIC(38, 18),
    wallet_id         UUID REFERENCES wallet (id) ON DELETE CASCADE,
    descripcion       VARCHAR(255),
    CONSTRAINT uq_transaccion_origen UNIQUE (usuario_id, origen, id_externo)
);

CREATE INDEX ix_transaccion_usuario_fecha ON transaccion (usuario_id, fecha);

CREATE TABLE precio_historico (
    activo     VARCHAR(64)     NOT NULL,
    instante   TIMESTAMPTZ     NOT NULL,
    precio_usd NUMERIC(38, 18) NOT NULL,
    fuente     VARCHAR(32)     NOT NULL,
    PRIMARY KEY (activo, instante)
);

CREATE TABLE trm (
    fecha       DATE PRIMARY KEY,
    cop_por_usd NUMERIC(12, 2) NOT NULL
);
