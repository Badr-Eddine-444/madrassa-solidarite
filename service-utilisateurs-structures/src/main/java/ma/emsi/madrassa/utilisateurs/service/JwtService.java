package ma.emsi.madrassa.utilisateurs.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import ma.emsi.madrassa.utilisateurs.config.JwtProperties;
import ma.emsi.madrassa.utilisateurs.config.UserPrincipal;
import ma.emsi.madrassa.utilisateurs.entity.Role;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(JwtProperties jwtProperties) {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("La clé JWT_SECRET doit contenir au moins 32 octets");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = jwtProperties.getExpirationMs();
    }

    public String generateToken(Utilisateur utilisateur) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(expirationMs);

        List<String> roles = utilisateur.getRoles().stream()
                .map(Role::getCode)
                .sorted()
                .toList();

        String structureId = utilisateur.getStructure() != null
                ? utilisateur.getStructure().getId().toString()
                : null;

        return Jwts.builder()
                .subject(utilisateur.getId().toString())
                .claim("email", utilisateur.getEmail())
                .claim("roles", roles)
                .claim("structureId", structureId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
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
