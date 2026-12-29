package ar.posada.listing;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;

record PropertyRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull PropertyType type,
        @NotBlank @Size(max = 2000) String description,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 80) String province,
        @NotBlank @Size(max = 160) String address,
        Set<@NotNull Amenity> amenities,
        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude) {

    @AssertTrue(message = "Indicá latitud y longitud, o ninguna")
    boolean isLocationComplete() {
        return (latitude == null) == (longitude == null);
    }
}
