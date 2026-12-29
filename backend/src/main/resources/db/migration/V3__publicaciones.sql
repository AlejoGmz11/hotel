CREATE TABLE property (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    host_id     BIGINT        NOT NULL REFERENCES app_user (id),
    name        VARCHAR(120)  NOT NULL,
    type        VARCHAR(20)   NOT NULL CHECK (type IN ('HOTEL', 'INN', 'CABIN', 'APARTMENT')),
    description VARCHAR(2000) NOT NULL,
    city        VARCHAR(80)   NOT NULL,
    province    VARCHAR(80)   NOT NULL,
    address     VARCHAR(160)  NOT NULL,
    published   BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL
);
CREATE INDEX property_host_id_idx ON property (host_id);

CREATE TABLE property_amenity (
    property_id BIGINT      NOT NULL REFERENCES property (id) ON DELETE CASCADE,
    amenity     VARCHAR(30) NOT NULL,
    PRIMARY KEY (property_id, amenity)
);

CREATE TABLE room_type (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    property_id     BIGINT        NOT NULL REFERENCES property (id) ON DELETE CASCADE,
    name            VARCHAR(80)   NOT NULL,
    capacity        INTEGER       NOT NULL CHECK (capacity > 0),
    price_per_night NUMERIC(8, 2) NOT NULL CHECK (price_per_night > 0)
);
CREATE INDEX room_type_property_id_idx ON room_type (property_id);

-- Cada habitación es una fila: las reservas van a apuntar a una en particular.
CREATE TABLE room (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    room_type_id BIGINT  NOT NULL REFERENCES room_type (id) ON DELETE CASCADE,
    code         INTEGER NOT NULL,
    active       BOOLEAN NOT NULL,
    UNIQUE (room_type_id, code)
);

CREATE TABLE photo (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    property_id BIGINT       NOT NULL REFERENCES property (id) ON DELETE CASCADE,
    url         VARCHAR(500) NOT NULL,
    storage_key VARCHAR(200) NOT NULL,
    position    INTEGER      NOT NULL
);
CREATE INDEX photo_property_id_idx ON photo (property_id);
