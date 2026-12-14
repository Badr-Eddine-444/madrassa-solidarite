package ma.emsi.madrassa.dons.dto;

import java.time.Instant;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutDon;

/** Réponse Don avec quantités et solde disponible calculé côté serveur (RM-06). */
public record DonResponse(
        UUID id,
        UUID donateurId,
        UUID besoinCibleId,
        String categorieCode,
        int quantiteProposee,
        int quantiteAcceptee,
        int quantiteAffectee,
        int quantiteRecue,
        int soldeDisponible,
        String unite,
        String etatDescriptif,
        StatutDon statut,
        Instant dateCreation,
        Instant dateAnnulation,
        String motifAnnulation) {

    public static DonResponse of(Don don) {
        return new DonResponse(
                don.getId(),
                don.getDonateurId(),
                don.getBesoinCibleId(),
                don.getCategorieCode(),
                don.getQuantiteProposee(),
                don.getQuantiteAcceptee(),
                don.getQuantiteAffectee(),
                don.getQuantiteRecue(),
                don.soldeDisponible(),
                don.getUnite(),
                don.getEtatDescriptif(),
                don.getStatut(),
                don.getDateCreation(),
                don.getDateAnnulation(),
                don.getMotifAnnulation());
    }
}
