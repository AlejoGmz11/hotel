package ar.posada.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

record LoginRequest(@NotBlank String email, @NotBlank @Size(max = 72) String password) {

    LoginRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
