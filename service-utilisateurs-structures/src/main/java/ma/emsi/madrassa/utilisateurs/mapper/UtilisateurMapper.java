package ma.emsi.madrassa.utilisateurs.mapper;

import ma.emsi.madrassa.utilisateurs.dto.UtilisateurResponse;
import ma.emsi.madrassa.utilisateurs.entity.Role;
import ma.emsi.madrassa.utilisateurs.entity.Utilisateur;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class UtilisateurMapper {

    public UtilisateurResponse toResponse(Utilisateur utilisateur) {
        UUID structureId = utilisateur.getStructure() != null
                ? utilisateur.getStructure().getId()
                : null;
        List<String> roles = utilisateur.getRoles().stream()
                .map(Role::getCode)
                .sorted()
                .toList();
        return new UtilisateurResponse(
                utilisateur.getId(),
                utilisateur.getNom(),
                utilisateur.getEmail(),
                utilisateur.getStatut(),
                structureId,
                roles,
                utilisateur.getDateCreation()
        );
    }
}
