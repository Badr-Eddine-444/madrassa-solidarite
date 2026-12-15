package ma.emsi.madrassa.utilisateurs.dto;

import ma.emsi.madrassa.utilisateurs.entity.StatutUtilisateur;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record UtilisateurResponse(
        UUID id,
        String nom,
        String email,
        StatutUtilisateur statut,
        UUID structureId,
        List<String> roles,
        LocalDateTime dateCreation
) {
}
