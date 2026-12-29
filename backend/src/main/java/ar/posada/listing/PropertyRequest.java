package ar.posada.listing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

record PropertyRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull PropertyType type,
        @NotBlank @Size(max = 2000) String description,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 80) String province,
        @NotBlank @Size(max = 160) String address,
        Set<@NotNull Amenity> amenities) {
}
