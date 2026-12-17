package ma.emsi.madrassa.dons.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.client.BesoinsClient;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AnnulationRequest;
import ma.emsi.madrassa.dons.dto.DonCreationRequest;
import ma.emsi.madrassa.dons.dto.DonResponse;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutDon;
import ma.emsi.madrassa.dons.exception.AccesRefuseException;
import ma.emsi.madrassa.dons.exception.ConflitMetierException;
import ma.emsi.madrassa.dons.exception.RessourceIntrouvableException;
import ma.emsi.madrassa.dons.repository.CategorieMaterielRepository;
import ma.emsi.madrassa.dons.repository.DonRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles métier des propositions de don (RM-03, RM-06, RM-09, §7.2).
 * Chaque transition émet un événement d'audit (RM-12).
 */
@Service
public class DonService {

    private final DonRepository donRepository;
    private final CategorieMaterielRepository categorieRepository;
    private final BesoinsClient besoinsClient;
    private final AuditEvenementPublisher auditPublisher;
    private final AffectationService affectationService;

    public DonService(
            DonRepository donRepository,
            CategorieMaterielRepository categorieRepository,
            BesoinsClient besoinsClient,
            AuditEvenementPublisher auditPublisher,
            AffectationService affectationService) {
        this.donRepository = donRepository;
        this.categorieRepository = categorieRepository;
        this.besoinsClient = besoinsClient;
        this.auditPublisher = auditPublisher;
        this.affectationService = affectationService;
    }

    /** Proposition de don, ciblée (besoinCibleId) ou non (RM-03). Rôle DONATEUR requis. */
    @Transactional
    public DonResponse creer(DonCreationRequest request, UtilisateurCourant utilisateur) {
        exigerRole(utilisateur, "DONATEUR");

        categorieRepository
                .findByCodeAndActifTrue(request.categorieCode())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Catégorie de matériel inconnue ou inactive : " + request.categorieCode()));

        if (request.besoinCibleId() != null) {
            // Vérification de l'existence du besoin chez Badr (référence logique, pas de FK).
            besoinsClient.verifierBesoinExistant(request.besoinCibleId());
        }

        Don don = Don.builder()
                .id(UUID.randomUUID())
                .donateurId(utilisateur.id())
                .besoinCibleId(request.besoinCibleId())
                .categorieCode(request.categorieCode())
                .quantiteProposee(request.quantiteProposee())
                .quantiteAcceptee(0)
                .quantiteAffectee(0)
                .quantiteRecue(0)
                .unite(request.unite())
                .etatDescriptif(request.etatDescriptif())
                .statut(StatutDon.PROPOSE)
                .dateCreation(Instant.now())
                .build();

        Don enregistre = donRepository.save(don);
        auditPublisher.publier(
                utilisateur.id(),
                "DON_PROPOSE",
                "DON",
                enregistre.getId().toString(),
                "categorie=" + enregistre.getCategorieCode()
                        + ",quantite=" + enregistre.getQuantiteProposee()
                        + ",unite=" + enregistre.getUnite()
                        + ",besoinCibleId=" + enregistre.getBesoinCibleId());
        return DonResponse.of(enregistre);
    }

    /** Suivi de ses propres propositions par le donateur (RM-03). */
    @Transactional(readOnly = true)
    public PageResponse<DonResponse> mesDons(
            UtilisateurCourant utilisateur, StatutDon statut, int page, int taille) {
        exigerRole(utilisateur, "DONATEUR");
        Page<Don> resultats;
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.DESC, "dateCreation"));
        if (statut == null) {
            resultats = donRepository.findByDonateurId(utilisateur.id(), pageable);
        } else {
            resultats = donRepository.findByDonateurIdAndStatut(utilisateur.id(), statut, pageable);
        }
        return PageResponse.of(resultats.map(DonResponse::of));
    }

    /** Offres non ciblées encore disponibles, pour le coordinateur (RM-03). */
    @Transactional(readOnly = true)
    public PageResponse<DonResponse> donsNonCibles(UtilisateurCourant utilisateur, int page, int taille) {
        exigerRole(utilisateur, "COORDINATEUR");
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.DESC, "dateCreation"));
        return PageResponse.of(
                donRepository.findNonCiblesDisponibles(StatutDon.PROPOSE, pageable).map(DonResponse::of));
    }

    /**
     * Annulation par le donateur propriétaire (§7.2) : motif obligatoire,
     * historisé ; les quantités déjà reçues restent tracées.
     */
    @Transactional
    public DonResponse annuler(UUID donId, AnnulationRequest request, UtilisateurCourant utilisateur) {
        exigerRole(utilisateur, "DONATEUR");
        Don don = donRepository
                .findById(donId)
                .orElseThrow(() -> new RessourceIntrouvableException("Don introuvable : " + donId));

        if (!don.getDonateurId().equals(utilisateur.id())) {
            throw new AccesRefuseException("Seul le donateur propriétaire peut annuler ce don");
        }
        if (don.getStatut() == StatutDon.ANNULE) {
            throw new ConflitMetierException("Ce don est déjà annulé (RM-09 : pas de réactivation silencieuse)");
        }

        don.setStatut(StatutDon.ANNULE);
        don.setMotifAnnulation(request.motif());
        don.setDateAnnulation(Instant.now());
        Don enregistre = donRepository.save(don);

        // §7.2 : libérer les quantités non distribuées (affectations actives
        // annulées) ; les quantités déjà reçues restent tracées.
        affectationService.annulerAffectationsActivesDuDon(enregistre.getId(), utilisateur.id());

        auditPublisher.publier(
                utilisateur.id(),
                "DON_ANNULE",
                "DON",
                enregistre.getId().toString(),
                "motif=" + request.motif());
        return DonResponse.of(enregistre);
    }

    static void exigerRole(UtilisateurCourant utilisateur, String role) {
        if (!utilisateur.aRole(role)) {
            throw new AccesRefuseException("Rôle " + role + " requis pour cette opération");
        }
    }

    /** Référentiel actif ordonné par libellé (alimente le select du formulaire de don). */
    @Transactional(readOnly = true)
    public List<ma.emsi.madrassa.dons.dto.CategorieMaterielResponse> categoriesActives() {
        return categorieRepository.findByActifTrueOrderByLibelleAsc().stream()
                .map(ma.emsi.madrassa.dons.dto.CategorieMaterielResponse::of)
                .toList();
    }
}
