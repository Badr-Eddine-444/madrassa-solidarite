package ma.emsi.madrassa.dons.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.audit.IndicateurPublisher;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.dto.ReceptionRequest;
import ma.emsi.madrassa.dons.dto.ReceptionResponse;
import ma.emsi.madrassa.dons.entity.Affectation;
import ma.emsi.madrassa.dons.entity.ConfirmationReception;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutAffectation;
import ma.emsi.madrassa.dons.exception.AccesRefuseException;
import ma.emsi.madrassa.dons.exception.ConflitMetierException;
import ma.emsi.madrassa.dons.exception.QuantiteDepasseeException;
import ma.emsi.madrassa.dons.exception.RegleMetierException;
import ma.emsi.madrassa.dons.exception.RessourceIntrouvableException;
import ma.emsi.madrassa.dons.repository.AffectationRepository;
import ma.emsi.madrassa.dons.repository.ConfirmationReceptionRepository;
import ma.emsi.madrassa.dons.repository.DonRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirmations de réception (RM-08) : seul le représentant de la structure
 * destinataire confirme — jamais le coordinateur (§3.5 du guide personnel).
 * Append-only : une réception n'est jamais modifiée ni supprimée.
 */
@Service
public class ReceptionService {

    private final AffectationRepository affectationRepository;
    private final ConfirmationReceptionRepository confirmationRepository;
    private final DonRepository donRepository;
    private final AuditEvenementPublisher auditPublisher;
    private final IndicateurPublisher indicateurPublisher;

    public ReceptionService(
            AffectationRepository affectationRepository,
            ConfirmationReceptionRepository confirmationRepository,
            DonRepository donRepository,
            AuditEvenementPublisher auditPublisher,
            IndicateurPublisher indicateurPublisher) {
        this.affectationRepository = affectationRepository;
        this.confirmationRepository = confirmationRepository;
        this.donRepository = donRepository;
        this.auditPublisher = auditPublisher;
        this.indicateurPublisher = indicateurPublisher;
    }

    /**
     * Confirme une réception (partielle ou complète). Le cumul ne doit pas
     * dépasser la quantité acceptée (RM-08 → 409 QUANTITE_DEPASSE) ; un écart
     * signalé (conforme=false) exige un commentaire et ne clôture jamais
     * automatiquement (§7.2).
     */
    @Transactional
    public ReceptionResponse confirmer(UUID affectationId, ReceptionRequest request, UtilisateurCourant utilisateur) {
        DonService.exigerRole(utilisateur, "REPRESENTANT");
        if (utilisateur.structureId() == null) {
            throw new AccesRefuseException("Représentant sans structure rattachée : réception impossible");
        }

        Affectation affectation = affectationRepository
                .findByIdForUpdate(affectationId)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Affectation introuvable : " + affectationId));
        if (!affectation.getStructureId().equals(utilisateur.structureId())) {
            throw new AccesRefuseException(
                    "Seul le représentant de la structure destinataire confirme la réception (RM-08)");
        }
        if (affectation.getDecision() != DecisionAffectation.ACCEPTEE
                && affectation.getDecision() != DecisionAffectation.PARTIELLEMENT_ACCEPTEE) {
            throw new RegleMetierException(
                    "Affectation non acceptée : réception impossible (décision = "
                            + affectation.getDecision() + ")");
        }
        if (affectation.getStatut() == StatutAffectation.ANNULEE
                || affectation.getStatut() == StatutAffectation.REFUSEE) {
            throw new ConflitMetierException(
                    "Affectation " + affectation.getStatut() + " : réception impossible (RM-09)");
        }

        boolean conforme = request.conforme() == null || request.conforme();
        if (!conforme && (request.commentaireEcart() == null || request.commentaireEcart().isBlank())) {
            throw new RegleMetierException(
                    "Commentaire d'écart obligatoire lorsque le matériel est non conforme (§7.2)");
        }

        int plafond = affectation.getQuantiteAcceptee() == null ? 0 : affectation.getQuantiteAcceptee();
        long dejaRecu = confirmationRepository.sumQuantiteRecueByAffectation(affectationId);
        long cumul = dejaRecu + request.quantiteRecue();
        if (cumul > plafond) {
            throw new QuantiteDepasseeException(
                    "Cumul reçu " + cumul + " supérieur à la quantité acceptée (" + plafond + ") — RM-08");
        }

        ConfirmationReception confirmation = ConfirmationReception.builder()
                .id(UUID.randomUUID())
                .affectationId(affectationId)
                .quantiteRecue(request.quantiteRecue())
                .dateReception(request.dateReception())
                .conforme(conforme)
                .commentaireEcart(conforme ? null : request.commentaireEcart())
                .confirmePar(utilisateur.id())
                .dateCreation(Instant.now())
                .build();
        ConfirmationReception enregistree = confirmationRepository.save(confirmation);

        Instant maintenant = Instant.now();
        if (!conforme) {
            affectation.setStatut(StatutAffectation.CONTESTEE);
        } else if (cumul >= plafond) {
            affectation.setStatut(StatutAffectation.RECUE);
        } else {
            affectation.setStatut(StatutAffectation.PARTIELLEMENT_RECUE);
        }
        affectation.setDateModification(maintenant);
        affectationRepository.save(affectation);

        Don don = donRepository
                .findById(affectation.getDonId())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Don introuvable : " + affectation.getDonId()));
        recalculerDon(don);

        auditPublisher.publier(
                utilisateur.id(),
                conforme ? "RECEPTION_CONFIRMEE" : "ECART_SIGNALE",
                "AFFECTATION",
                affectationId.toString(),
                "quantiteRecue=" + request.quantiteRecue()
                        + ",cumul=" + cumul
                        + ",soldeRestant=" + (plafond - cumul)
                        + ",conforme=" + conforme
                        + ",categorie=" + don.getCategorieCode()
                        + (conforme ? "" : ",commentaire=" + request.commentaireEcart()));

        // F9 : une réception confirmée fait évoluer les indicateurs publics
        // (renvoyés après commit, non bloquants — idem audit).
        if (conforme) {
            indicateurPublisher.demanderRecalculApresCommit("RECEPTION_CONFIRMEE");
        }

        return ReceptionResponse.of(enregistree, cumul, plafond - cumul);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReceptionResponse> historique(
            UUID affectationId, UtilisateurCourant utilisateur, int page, int taille) {
        AffectionAcces acces = exigerAccesHistorique(affectationId, utilisateur);
        // Historique paginé par date de réception ; cumul/solde par ligne recalculés.
        Affectation affectation = acces.affectation();
        int plafond = affectation.getQuantiteAcceptee() == null ? 0 : affectation.getQuantiteAcceptee();
        List<ConfirmationReception> toutes =
                confirmationRepository.findByAffectationIdOrderByDateReceptionAsc(affectationId);
        var pageable = PageRequest.of(page, taille);
        int from = Math.min((int) pageable.getOffset(), toutes.size());
        int to = Math.min(from + taille, toutes.size());
        List<ReceptionResponse> contenu = new java.util.ArrayList<>();
        long cumul = 0;
        for (int i = 0; i < toutes.size(); i++) {
            cumul += toutes.get(i).getQuantiteRecue();
            if (i >= from && i < to) {
                contenu.add(ReceptionResponse.of(toutes.get(i), cumul, plafond - cumul));
            }
        }
        var springPage = new org.springframework.data.domain.PageImpl<>(
                contenu, pageable, toutes.size());
        return PageResponse.of(springPage);
    }

    /**
     * Autorisation de lecture de l'historique : coordinateur, représentant de
     * la structure destinataire, ou donateur propriétaire du don (voir son
     * don suivi). Tout autre utilisateur reçoit un 403 (revue Sprint 6).
     */
    private AffectionAcces exigerAccesHistorique(UUID affectationId, UtilisateurCourant utilisateur) {
        Affectation affectation = affectationRepository
                .findById(affectationId)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Affectation introuvable : " + affectationId));
        if (utilisateur.aRole("COORDINATEUR")) {
            return new AffectionAcces(affectation);
        }
        if (utilisateur.aRole("REPRESENTANT")
                && utilisateur.structureId() != null
                && affectation.getStructureId().equals(utilisateur.structureId())) {
            return new AffectionAcces(affectation);
        }
        if (utilisateur.aRole("DONATEUR")) {
            Don don = donRepository.findById(affectation.getDonId()).orElse(null);
            if (don != null && don.getDonateurId().equals(utilisateur.id())) {
                return new AffectionAcces(affectation);
            }
        }
        throw new AccesRefuseException(
                "Accès à l'historique des réceptions refusé pour cette affectation");
    }

    private record AffectionAcces(Affectation affectation) {}

    /** Recalcule quantiteRecue et le statut global du don (§10.2) depuis les confirmations. */
    void recalculerDon(Don don) {
        List<Affectation> actives = affectationRepository.findByDonIdAndStatutNotIn(
                don.getId(),
                java.util.EnumSet.of(StatutAffectation.REFUSEE, StatutAffectation.ANNULEE));
        int affectee = actives.stream().mapToInt(Affectation::getQuantiteAffectee).sum();
        int acceptee = actives.stream()
                .mapToInt(a -> a.getQuantiteAcceptee() == null ? 0 : a.getQuantiteAcceptee())
                .sum();
        long recue = actives.stream()
                .mapToLong(a -> confirmationRepository.sumQuantiteRecueByAffectation(a.getId()))
                .sum();
        don.setQuantiteAffectee(affectee);
        don.setQuantiteAcceptee(acceptee);
        don.setQuantiteRecue((int) recue);
        if (don.getStatut() != ma.emsi.madrassa.dons.entity.StatutDon.ANNULE) {
            if (recue > 0 && recue < acceptee) {
                don.setStatut(ma.emsi.madrassa.dons.entity.StatutDon.PARTIELLEMENT_DISTRIBUE);
            } else if (recue >= acceptee && acceptee > 0 && recue >= don.getQuantiteProposee()) {
                don.setStatut(ma.emsi.madrassa.dons.entity.StatutDon.DISTRIBUE);
            } else if (affectee > 0 && affectee < don.getQuantiteProposee()) {
                don.setStatut(ma.emsi.madrassa.dons.entity.StatutDon.PARTIELLEMENT_AFFECTE);
            } else if (affectee >= don.getQuantiteProposee() && don.getQuantiteProposee() > 0) {
                don.setStatut(ma.emsi.madrassa.dons.entity.StatutDon.AFFECTE);
            } else {
                don.setStatut(ma.emsi.madrassa.dons.entity.StatutDon.PROPOSE);
            }
        }
        donRepository.save(don);
    }
}
