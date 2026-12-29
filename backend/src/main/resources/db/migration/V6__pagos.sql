ALTER TABLE booking
    -- Identifica la reserva ante el proveedor de pagos. Es al azar para que no se repita
    -- aunque se vacíe la base: un pago viejo nunca puede confirmar una reserva nueva.
    ADD COLUMN payment_reference VARCHAR(36)  NOT NULL DEFAULT gen_random_uuid()::text,
    ADD COLUMN charge_ars        NUMERIC(14, 2),
    ADD COLUMN expires_at        TIMESTAMPTZ,
    ADD COLUMN checkout_url      VARCHAR(500);
ALTER TABLE booking ADD CONSTRAINT booking_payment_reference_key UNIQUE (payment_reference);
-- Sin vencimiento, una reserva sin pagar apartaría la habitación para siempre.
ALTER TABLE booking ADD CONSTRAINT booking_pending_expires
    CHECK (status <> 'PENDING_PAYMENT' OR expires_at IS NOT NULL);

CREATE TABLE payment (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id  BIGINT         NOT NULL REFERENCES booking (id) ON DELETE CASCADE,
    provider    VARCHAR(20)    NOT NULL,
    external_id VARCHAR(64)    NOT NULL,
    status      VARCHAR(20)    NOT NULL,
    amount      NUMERIC(14, 2) NOT NULL,
    currency    VARCHAR(3)     NOT NULL,
    created_at  TIMESTAMPTZ    NOT NULL,
    updated_at  TIMESTAMPTZ    NOT NULL,
    -- El mismo aviso puede llegar muchas veces: cada pago se guarda una sola.
    UNIQUE (provider, external_id)
);
CREATE INDEX payment_booking_id_idx ON payment (booking_id);
