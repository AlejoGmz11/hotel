CREATE TABLE booking (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    room_id         BIGINT         NOT NULL REFERENCES room (id),
    guest_id        BIGINT         NOT NULL REFERENCES app_user (id),
    check_in        DATE           NOT NULL,
    check_out       DATE           NOT NULL,
    guests          INTEGER        NOT NULL CHECK (guests > 0),
    guest_name      VARCHAR(80)    NOT NULL,
    phone           VARCHAR(30)    NOT NULL,
    -- El precio queda congelado al reservar.
    price_per_night NUMERIC(8, 2)  NOT NULL,
    service_fee     NUMERIC(10, 2) NOT NULL,
    total           NUMERIC(10, 2) NOT NULL,
    status          VARCHAR(20)    NOT NULL
        CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'EXPIRED')),
    created_at      TIMESTAMPTZ    NOT NULL,
    CHECK (check_out > check_in)
);
CREATE INDEX booking_guest_id_idx ON booking (guest_id);

-- La regla contra la doble reserva vive acá: dos reservas vigentes de una misma habitación
-- no pueden cruzarse. El rango [) deja libre el día de salida para otro huésped.
ALTER TABLE booking ADD CONSTRAINT booking_no_overlap
    EXCLUDE USING gist (room_id WITH =, daterange(check_in, check_out, '[)') WITH &&)
    WHERE (status IN ('PENDING_PAYMENT', 'CONFIRMED'));
