-- Una reseña por estadía. El alojamiento sale de la reserva.
CREATE TABLE review (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id BIGINT        NOT NULL UNIQUE REFERENCES booking (id) ON DELETE CASCADE,
    rating     INTEGER       NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment    VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL
);

CREATE TABLE favorite (
    user_id     BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    property_id BIGINT      NOT NULL REFERENCES property (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, property_id)
);
CREATE INDEX favorite_property_id_idx ON favorite (property_id);

-- La ubicación es opcional: lo que no la tiene no aparece en el mapa.
ALTER TABLE property
    ADD COLUMN latitude  NUMERIC(8, 5) CHECK (latitude BETWEEN -90 AND 90),
    ADD COLUMN longitude NUMERIC(8, 5) CHECK (longitude BETWEEN -180 AND 180);
ALTER TABLE property ADD CONSTRAINT property_location_complete
    CHECK ((latitude IS NULL) = (longitude IS NULL));
