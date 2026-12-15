package ma.emsi.madrassa.utilisateurs.dto;

public record AuthResponse(
        String token,
        UtilisateurResponse utilisateur
) {
}
