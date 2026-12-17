package ma.emsi.madrassa.dons.service;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.client.BesoinsClient;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AffectationCreationRequest;
import ma.emsi.madrassa.dons.dto.AffectationResponse;
import ma.emsi.madrassa.dons.dto.CouvertureResponse;
import ma.emsi.madrassa.dons.dto.DecisionRequest;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.entity.Affectation;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutAffectation;
import ma.emsi.madrassa.dons.entity.StatutDon;
import ma.emsi.madrassa.dons.exception.AccesRefuseException;
import ma.emsi.madrassa.dons.exception.ConflitMetierException;
import ma.emsi.madrassa.dons.exception.QuantiteDepasseeException;
import ma.emsi.madrassa.dons.exception.RegleMetierException;
import ma.emsi.madrassa.dons.exception.RessourceIntrouvableException;
import ma.emsi.madrassa.dons.repository.AffectationRepository;
import ma.emsi.madrassa.dons.repository.DonRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles métier des affectations (RM-03 à RM-06, RM-11, RM-12).
 *
 * <p>La quantité demandée du besoin vit chez Badr : elle est lue via le client
 * interne, puis la somme des affectations est recalculée dans la transaction
 * locale. Deux verrous pessimistes sérialisent les créations concurrentes :
 * le don (SELECT … FOR UPDATE sur le don, ordre don → besoin) puis une ligne
 * de contrôle par besoin (table verrou_besoin, verrou si absent, Sprint 4),
 * avant la lecture du résiduel — sans modifier le schéma de Badr.
 */
@Service
public class AffectationService {

    private static final Set<StatutAffectation> STATUTS_INACTIFS =
            EnumSet.of(StatutAffectation.REFUSEE, StatutAffectation.ANNULEE);

    private final AffectationRepository affectationRepository;
    private final DonRepository donRepository;
    private final ma.emsi.madrassa.dons.repository.ConfirmationReceptionRepository confirmationRepository;
    private final ma.emsi.madrassa.dons.repository.VerrouBesoinRepository verrouBesoinRepository;
    private final BesoinsClient besoinsClient;
    private final ma.emsi.madrassa.dons.client.StructuresClient structuresClient;
    private final ma.emsi.madrassa.dons.repository.CategorieMaterielRepository categorieRepository;
    private final AuditEvenementPublisher auditPublisher;
    private final ReceptionService receptionService;

    public AffectationService(
            AffectationRepository affectationRepository,
            DonRepository donRepository,
            ma.emsi.madrassa.dons.repository.ConfirmationReceptionRepository confirmationRepository,
            ma.emsi.madrassa.dons.repository.VerrouBesoinRepository verrouBesoinRepository,
            BesoinsClient besoinsClient,
            ma.emsi.madrassa.dons.client.StructuresClient structuresClient,
            ma.emsi.madrassa.dons.repository.CategorieMaterielRepository categorieRepository,
            AuditEvenementPublisher auditPublisher,
            ReceptionService receptionService) {
        this.affectationRepository = affectationRepository;
        this.donRepository = donRepository;
        this.confirmationRepository = confirmationRepository;
        this.verrouBesoinRepository = verrouBesoinRepository;
        this.besoinsClient = besoinsClient;
        this.structuresClient = structuresClient;
        this.categorieRepository = categorieRepository;
        this.auditPublisher = auditPublisher;
        this.receptionService = receptionService;
    }

    /**
     * Création d'une affectation par le coordinateur (RM-05).
     * Contrôles : don existant et non annulé, besoin lisible chez Badr,
     * structure du besoin validée (RM-01), compatibilité catégorie/unité
     * (RM-11), quantité ≤ solde du don et ≤ résiduel du besoin (RM-06).
     */
    @Transactional
    public AffectationResponse creer(AffectationCreationRequest request, UtilisateurCourant utilisateur) {
        DonService.exigerRole(utilisateur, "COORDINATEUR");

        Don don = donRepository
                .findByIdForUpdate(request.donId())
                .orElseThrow(() -> new RessourceIntrouvableException("Don introuvable : " + request.donId()));
        if (don.getStatut() == StatutDon.ANNULE) {
            throw new RegleMetierException("Don annulé : nouvelles affectations bloquées (§7.2)");
        }

        var besoin = besoinsClient.getBesoin(request.besoinId());
        // RM-01 : la structure destinataire doit exister et être validée
        // chez Badr avant toute affectation — jamais tranché localement.
        structuresClient.exigerStructureValidee(besoin.structureId());

        // RM-11 : catégorie comparée sur le libellé officiel (mon
        // référentiel joint code↔libellé ; Badr expose le libellé).
        String libelleDon = categorieRepository
                .findByCodeAndActifTrue(don.getCategorieCode())
                .map(c -> c.getLibelle())
                .orElse(don.getCategorieCode());
        boolean categorieOk = besoin.categorieLibelle() != null
                && besoin.categorieLibelle().trim().equalsIgnoreCase(libelleDon.trim());
        if (!categorieOk || !don.getUnite().equals(besoin.unite())) {
            throw new RegleMetierException(
                    "Catégorie ou unité incompatible entre le don et le besoin (RM-11)");
        }

        int soldeDon = soldeDisponible(don);
        if (request.quantite() > soldeDon) {
            throw new QuantiteDepasseeException(
                    "Quantité " + request.quantite() + " supérieure au solde disponible du don ("
                            + soldeDon + ") — RM-06");
        }

        // Verrou par besoin (RM-06, référentiel §6.5) : sérialise les
        // affectations concurrentes sur le même besoin AVANT la lecture du
        // résiduel et l'écriture. La ligne de contrôle est créée si absente.
        verrouBesoinRepository.insertIfAbsent(request.besoinId());
        verrouBesoinRepository.findByBesoinIdForUpdate(request.besoinId());

        long reserve = affectationRepository.sumQuantiteReserveeByBesoin(
                request.besoinId(), DecisionAffectation.REFUSEE, StatutAffectation.ANNULEE);
        long residuel = besoin.quantiteDemandee() - reserve;
        if (request.quantite() > residuel) {
            throw new QuantiteDepasseeException(
                    "Quantité " + request.quantite() + " supérieure au besoin résiduel ("
                            + residuel + ") — RM-06");
        }

        Instant maintenant = Instant.now();
        Affectation affectation = Affectation.builder()
                .id(UUID.randomUUID())
                .donId(don.getId())
                .besoinId(request.besoinId())
                .structureId(besoin.structureId())
                .quantiteAffectee(request.quantite())
                .decision(DecisionAffectation.EN_ATTENTE)
                .statut(StatutAffectation.PROPOSEE)
                .dateCreation(maintenant)
                .dateModification(maintenant)
                .build();
        Affectation enregistree = affectationRepository.save(affectation);

        recalculerCompteurs(don);
        auditPublisher.publier(
                utilisateur.id(),
                "AFFECTATION_CREEE",
                "AFFECTATION",
                enregistree.getId().toString(),
                "donId=" + don.getId()
                        + ",besoinId=" + request.besoinId()
                        + ",structureId=" + besoin.structureId()
                        + ",quantite=" + request.quantite());
        return AffectationResponse.of(enregistree);
    }

    /**
     * Décision du représentant de la structure destinataire (RM-04) :
     * acceptation totale/partielle ou refus motivé. La quantité acceptée est
     * bornée par la quantité affectée et par le besoin résiduel hors cette
     * affectation (RM-06).
     */
    @Transactional
    public AffectationResponse decider(UUID affectationId, DecisionRequest request, UtilisateurCourant utilisateur) {
        DonService.exigerRole(utilisateur, "REPRESENTANT");
        if (utilisateur.structureId() == null) {
            throw new AccesRefuseException("Représentant sans structure rattachée : décision impossible");
        }
        if (request.decision() == DecisionAffectation.EN_ATTENTE) {
            throw new RegleMetierException("Décision EN_ATTENTE non autorisée : ACCEPTEE, PARTIELLEMENT_ACCEPTEE ou REFUSEE requise");
        }
        if (request.decision() == DecisionAffectation.REFUSEE
                && (request.motif() == null || request.motif().isBlank())) {
            throw new RegleMetierException("Motif obligatoire en cas de refus (RM-04)");
        }

        Affectation affectation = affectationRepository
                .findById(affectationId)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Affectation introuvable : " + affectationId));
        if (!affectation.getStructureId().equals(utilisateur.structureId())) {
            throw new AccesRefuseException(
                    "Seul le représentant de la structure destinataire peut décider (RM-04)");
        }
        if (affectation.getDecision() != DecisionAffectation.EN_ATTENTE) {
            throw new ConflitMetierException(
                    "Décision déjà rendue (" + affectation.getDecision() + ") — RM-09");
        }
        if (affectation.getStatut() == StatutAffectation.ANNULEE) {
            throw new ConflitMetierException("Affectation annulée (don annulé) : décision impossible");
        }

        int quantiteAcceptee = switch (request.decision()) {
            case REFUSEE -> 0;
            case ACCEPTEE -> request.quantiteAcceptee() != null
                    ? request.quantiteAcceptee()
                    : affectation.getQuantiteAffectee();
            case PARTIELLEMENT_ACCEPTEE -> {
                if (request.quantiteAcceptee() == null) {
                    throw new RegleMetierException(
                            "quantiteAcceptee requise pour une acceptation partielle (RM-04)");
                }
                yield request.quantiteAcceptee();
            }
            case EN_ATTENTE -> throw new RegleMetierException("Décision EN_ATTENTE non autorisée");
        };

        if (quantiteAcceptee < 0 || quantiteAcceptee > affectation.getQuantiteAffectee()) {
            throw new QuantiteDepasseeException(
                    "Quantité acceptée " + quantiteAcceptee
                            + " hors bornes [0, " + affectation.getQuantiteAffectee() + "] — RM-04");
        }
        if (request.decision() == DecisionAffectation.ACCEPTEE
                && quantiteAcceptee != affectation.getQuantiteAffectee()) {
            throw new RegleMetierException(
                    "Acceptation totale : quantiteAcceptee doit égaler la quantité affectée");
        }
        if (request.decision() == DecisionAffectation.PARTIELLEMENT_ACCEPTEE
                && (quantiteAcceptee <= 0 || quantiteAcceptee >= affectation.getQuantiteAffectee())) {
            throw new RegleMetierException(
                    "Acceptation partielle : 0 < quantiteAcceptee < quantité affectée");
        }

        if (quantiteAcceptee > 0) {
            var besoin = besoinsClient.getBesoin(affectation.getBesoinId());
            long couvertesHorsCette =
                    affectationRepository.sumQuantiteAccepteeByBesoin(
                            affectation.getBesoinId(),
                            List.of(DecisionAffectation.ACCEPTEE, DecisionAffectation.PARTIELLEMENT_ACCEPTEE));
            long residuel = besoin.quantiteDemandee() - couvertesHorsCette;
            if (quantiteAcceptee > residuel) {
                throw new QuantiteDepasseeException(
                        "Quantité acceptée " + quantiteAcceptee
                                + " supérieure au besoin résiduel (" + residuel + ") — RM-04/RM-06");
            }
        }

        Instant maintenant = Instant.now();
        affectation.setDecision(request.decision());
        affectation.setQuantiteAcceptee(quantiteAcceptee);
        affectation.setMotifDecision(request.motif());
        affectation.setDateDecision(maintenant);
        affectation.setDecidePar(utilisateur.id());
        affectation.setStatut(switch (request.decision()) {
            case ACCEPTEE -> StatutAffectation.ACCEPTEE;
            case PARTIELLEMENT_ACCEPTEE -> StatutAffectation.PARTIELLEMENT_ACCEPTEE;
            case REFUSEE -> StatutAffectation.REFUSEE;
            case EN_ATTENTE -> affectation.getStatut();
        });
        affectation.setDateModification(maintenant);
        Affectation enregistree = affectationRepository.save(affectation);

        Don don = donRepository
                .findById(affectation.getDonId())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Don introuvable : " + affectation.getDonId()));
        recalculerCompteurs(don);

        String action = switch (request.decision()) {
            case ACCEPTEE -> "AFFECTATION_ACCEPTEE";
            case PARTIELLEMENT_ACCEPTEE -> "AFFECTATION_PARTIELLEMENT_ACCEPTEE";
            case REFUSEE -> "AFFECTATION_REFUSEE";
            case EN_ATTENTE -> "AFFECTATION_CREEE";
        };
        auditPublisher.publier(
                utilisateur.id(),
                action,
                "AFFECTATION",
                enregistree.getId().toString(),
                "quantiteAcceptee=" + quantiteAcceptee
                        + ",quantiteAffectee=" + enregistree.getQuantiteAffectee()
                        + (request.motif() != null ? ",motif=" + request.motif() : ""));
        return AffectationResponse.of(enregistree);
    }

    /** Affectations en attente de décision pour la structure du représentant. */
    @Transactional(readOnly = true)
    public PageResponse<AffectationResponse> aDecider(UtilisateurCourant utilisateur, int page, int taille) {
        DonService.exigerRole(utilisateur, "REPRESENTANT");
        if (utilisateur.structureId() == null) {
            throw new AccesRefuseException("Représentant sans structure rattachée");
        }
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.ASC, "dateCreation"));
        return PageResponse.of(
                affectationRepository
                        .findByStructureIdAndDecisionAndStatut(
                                utilisateur.structureId(),
                                DecisionAffectation.EN_ATTENTE,
                                StatutAffectation.PROPOSEE,
                                pageable)
                        .map(AffectationResponse::of));
    }

    /** Affectations acceptées non encore regroupées, pour le coordinateur (RM-07). */
    @Transactional(readOnly = true)
    public PageResponse<AffectationResponse> disponibles(UtilisateurCourant utilisateur, int page, int taille) {
        DonService.exigerRole(utilisateur, "COORDINATEUR");
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.ASC, "dateCreation"));
        return PageResponse.of(
                affectationRepository
                        .findByDecisionInAndOperationIdIsNull(
                                List.of(DecisionAffectation.ACCEPTEE, DecisionAffectation.PARTIELLEMENT_ACCEPTEE),
                                pageable)
                        .map(AffectationResponse::of));
    }

    /** Affectations actives de la structure du représentant (écran réceptions, RM-08). */
    @Transactional(readOnly = true)
    public PageResponse<AffectationResponse> mesAffectations(UtilisateurCourant utilisateur, int page, int taille) {
        DonService.exigerRole(utilisateur, "REPRESENTANT");
        if (utilisateur.structureId() == null) {
            throw new AccesRefuseException("Représentant sans structure rattachée");
        }
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.ASC, "dateCreation"));
        return PageResponse.of(
                affectationRepository
                        .findByStructureIdAndStatutNotIn(
                                utilisateur.structureId(),
                                List.of(StatutAffectation.REFUSEE, StatutAffectation.ANNULEE),
                                pageable)
                        .map(AffectationResponse::of));
    }

    /**
     * Endpoint interne pour Badr (guide global §9, option a) :
     * quantités acceptées et reçues par besoin (RM-08 depuis le Sprint 3).
     */
    @Transactional(readOnly = true)
    public List<CouvertureResponse> couvertures(List<UUID> besoinIds) {
        return besoinIds.stream()
                .map(besoinId -> {
                    long acceptee = affectationRepository.sumQuantiteAccepteeByBesoin(
                            besoinId,
                            List.of(DecisionAffectation.ACCEPTEE, DecisionAffectation.PARTIELLEMENT_ACCEPTEE));
                    long recue = confirmationRepository.sumQuantiteRecueByBesoin(besoinId);
                    return new CouvertureResponse(besoinId, acceptee, recue);
                })
                .toList();
    }

    /**
     * Contrat réel de Badr ({@code DonsClientService}) : carte
     * {@code besoinId → quantité couverte}. La couverture = quantité
     * acceptée (décisions ACCEPTÉE + PARTIELLEMENT_ACCEPTÉE), conforme au
     * scénario du guide (affectation acceptée → jauge = quantité).
     */
    @Transactional(readOnly = true)
    public java.util.Map<UUID, Integer> couverturesCarte(List<UUID> besoinIds) {
        return besoinIds.stream()
                .collect(java.util.stream.Collectors.toMap(
                        java.util.function.Function.identity(),
                        besoinId -> (int) affectationRepository.sumQuantiteAccepteeByBesoin(
                                besoinId,
                                List.of(DecisionAffectation.ACCEPTEE, DecisionAffectation.PARTIELLEMENT_ACCEPTEE))));
    }

    /**
     * Cascade §7.2 appelée par DonService.annuler : les affectations actives
     * passent ANNULEE (une par une, avec événement d'audit) ; les quantités
     * déjà reçues restent tracées (aucune confirmation n'est effacée).
     */
    @Transactional
    public void annulerAffectationsActivesDuDon(UUID donId, UUID acteurId) {
        List<Affectation> actives = affectationRepository.findByDonIdAndStatutNotIn(donId, STATUTS_INACTIFS);
        Instant maintenant = Instant.now();
        for (Affectation affectation : actives) {
            affectation.setStatut(StatutAffectation.ANNULEE);
            affectation.setDateModification(maintenant);
            affectationRepository.save(affectation);
            auditPublisher.publier(
                    acteurId,
                    "AFFECTATION_ANNULEE",
                    "AFFECTATION",
                    affectation.getId().toString(),
                    "cause=DON_ANNULE,donId=" + donId);
        }
    }

    /**
     * Recalcule quantiteAffectee/Acceptee/Recue et le statut global du don
     * (RM-06, §10.2). Source unique depuis le Sprint 3 : {@link ReceptionService},
     * qui connaît aussi les confirmations.
     */
    public void recalculerCompteurs(Don don) {
        receptionService.recalculerDon(don);
    }

    private int soldeDisponible(Don don) {
        return don.soldeDisponible();
    }
}
