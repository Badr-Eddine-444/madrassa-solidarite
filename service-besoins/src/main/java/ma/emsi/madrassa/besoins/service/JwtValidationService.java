package ma.emsi.madrassa.besoins.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import ma.emsi.madrassa.besoins.config.JwtProperties;
import ma.emsi.madrassa.besoins.config.UserPrincipal;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Service
public class JwtValidationService {

    private final SecretKey signingKey;

    public JwtValidationService(JwtProperties jwtProperties) {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("La clé JWT_SECRET doit contenir au moins 32 octets");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public UserPrincipal extractPrincipal(String token) {
        Claims claims = parseClaims(token);
        UUID id = UUID.fromString(claims.getSubject());
        String email = claims.get("email", String.class);

        Object rawRoles = claims.get("roles");
        List<String> roles = rawRoles instanceof List<?> list
                ? list.stream().map(String::valueOf).toList()
                : List.of();

        String rawStructureId = claims.get("structureId", String.class);
        UUID structureId = (rawStructureId != null && !rawStructureId.isBlank())
                ? UUID.fromString(rawStructureId)
                : null;

        return new UserPrincipal(id, email, roles, structureId);
    }
}
