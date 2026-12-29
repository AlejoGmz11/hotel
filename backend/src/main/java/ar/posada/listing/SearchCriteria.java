package ar.posada.listing;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

/** Filtros de la búsqueda, tal como llegan en la URL. Todos son opcionales. */
record SearchCriteria(
        @Size(max = 80) String city,
        @DateTimeFormat(iso = ISO.DATE) LocalDate checkIn,
        @DateTimeFormat(iso = ISO.DATE) LocalDate checkOut,
        @Min(1) @Max(20) Integer guests,
        PropertyType type,
        @PositiveOrZero BigDecimal minPrice,
        @PositiveOrZero BigDecimal maxPrice,
        Set<Amenity> amenity,
        @Min(0) @Max(10_000) Integer page) {
}
