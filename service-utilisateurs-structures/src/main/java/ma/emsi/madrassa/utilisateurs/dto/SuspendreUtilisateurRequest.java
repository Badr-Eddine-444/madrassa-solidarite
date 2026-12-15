package ma.emsi.madrassa.utilisateurs.dto;

import ma.emsi.madrassa.utilisateurs.entity.StatutUtilisateur;

public record SuspendreUtilisateurRequest(
        StatutUtilisateur statut
) {
}
