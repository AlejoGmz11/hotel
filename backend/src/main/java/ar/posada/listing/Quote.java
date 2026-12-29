package ar.posada.listing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cuánto sale una estadía. Es la única cuenta: la usan el detalle y la reserva. */
public record Quote(int nights, BigDecimal pricePerNight, BigDecimal subtotal, BigDecimal serviceFee,
        BigDecimal total) {

    private static final BigDecimal SERVICE_FEE_RATE = new BigDecimal("0.08");

    static Quote of(BigDecimal pricePerNight, Stay stay) {
        BigDecimal subtotal = pricePerNight.multiply(BigDecimal.valueOf(stay.nights()));
        // El cargo por servicio se redondea a dólares enteros.
        BigDecimal fee = subtotal.multiply(SERVICE_FEE_RATE).setScale(0, RoundingMode.HALF_UP);
        return new Quote(stay.nights(), pricePerNight, subtotal, fee, subtotal.add(fee));
    }
}
