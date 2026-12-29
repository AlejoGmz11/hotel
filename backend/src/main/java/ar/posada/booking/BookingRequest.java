package ar.posada.booking;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** No trae precios: el importe lo calcula siempre el servidor. */
record BookingRequest(
        @NotNull Long roomTypeId,
        @NotNull LocalDate checkIn,
        @NotNull LocalDate checkOut,
        @NotNull @Min(1) @Max(20) Integer guests,
        @NotBlank @Size(max = 80) String guestName,
        @NotBlank @Size(max = 30) @Pattern(regexp = "[0-9+()\\- ]{6,30}") String phone) {
}
