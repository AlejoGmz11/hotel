package ar.posada.auth;

import ar.posada.config.AuthProperties;
import ar.posada.user.Role;
import ar.posada.user.User;
import ar.posada.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
class AuthService {

    /** Lo que devuelve un ingreso: el cuerpo de la respuesta y el token para la cookie. */
    record Session(AuthResponse response, String refreshToken) {
    }

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final AuthProperties properties;
    private final SecureRandom random = new SecureRandom();
    /** Para que un email inexistente tarde lo mismo que una contraseña errada. */
    private final String dummyHash;

    AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
            PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder, AuthProperties properties) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.dummyHash = passwordEncoder.encode("sin-usuario");
    }

    Session register(RegisterRequest request) {
        if (users.existsByEmail(request.email())) {
            throw emailTaken();
        }
        Role role = Boolean.TRUE.equals(request.host()) ? Role.HOST : Role.GUEST;
        User user = new User(request.email(), passwordEncoder.encode(request.password()),
                request.name(), role);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Otro registro con el mismo email ganó la carrera.
            throw emailTaken();
        }
        return openSession(user);
    }

    Session login(LoginRequest request) {
        User user = users.findByEmail(request.email()).orElse(null);
        String hash = user == null ? dummyHash : user.getPasswordHash();
        if (!passwordEncoder.matches(request.password(), hash) || user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
        }
        refreshTokens.deleteExpired(user, Instant.now());
        return openSession(user);
    }

    /** Cambia un refresh token por una sesión nueva; el usado deja de servir. */
    Session refresh(String refreshToken) {
        if (refreshToken == null) {
            throw sessionExpired();
        }
        String hash = sha256(refreshToken);
        RefreshToken stored = refreshTokens.findByTokenHash(hash).orElseThrow(AuthService::sessionExpired);
        if (refreshTokens.deleteByTokenHash(hash) == 0 || stored.getExpiresAt().isBefore(Instant.now())) {
            throw sessionExpired();
        }
        return openSession(stored.getUser());
    }

    void logout(String refreshToken) {
        if (refreshToken != null) {
            refreshTokens.deleteByTokenHash(sha256(refreshToken));
        }
    }

    private Session openSession(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("posada")
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTtl()))
                .build();
        String accessToken = jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(user, sha256(refreshToken), now.plus(properties.refreshTtl())));

        return new Session(new AuthResponse(accessToken, AuthResponse.UserResponse.from(user)), refreshToken);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ResponseStatusException emailTaken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con ese email");
    }

    private static ResponseStatusException sessionExpired() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión venció");
    }
}
