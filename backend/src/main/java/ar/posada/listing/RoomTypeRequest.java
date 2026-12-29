package ar.posada.listing;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** El precio es en dólares por noche. */
record RoomTypeRequest(
        @NotBlank @Size(max = 80) String name,
        @NotNull @Min(1) @Max(20) Integer capacity,
        @NotNull @DecimalMin("1") @Digits(integer = 6, fraction = 2) BigDecimal pricePerNight,
        @NotNull @Min(1) @Max(100) Integer rooms) {
}
