package ar.posada.listing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Dónde queda, a un kilómetro más o menos: el lugar exacto se muestra recién en la reserva. */
record Location(BigDecimal latitude, BigDecimal longitude) {

    static Location approximate(Property property) {
        return property.getLatitude() == null ? null : new Location(
                property.getLatitude().setScale(2, RoundingMode.HALF_UP),
                property.getLongitude().setScale(2, RoundingMode.HALF_UP));
    }
}
