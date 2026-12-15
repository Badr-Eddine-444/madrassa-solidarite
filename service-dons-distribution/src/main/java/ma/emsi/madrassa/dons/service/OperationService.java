package ma.emsi.madrassa.dons.service;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AffectationResponse;
import ma.emsi.madrassa.dons.dto.AjoutAffectationsRequest;
import ma.emsi.madrassa.dons.dto.OperationCreationRequest;
import ma.emsi.madrassa.dons.dto.OperationResponse;
import ma.emsi.madrassa.dons.dto.OperationStatutRequest;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.entity.Affectation;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;
import ma.emsi.madrassa.dons.entity.OperationDistribution;
import ma.emsi.madrassa.dons.entity.StatutAffectation;
import ma.emsi.madrassa.dons.entity.StatutOperation;
import ma.emsi.madrassa.dons.exception.AccesRefuseException;
import ma.emsi.madrassa.dons.exception.ConflitMetierException;
import ma.emsi.madrassa.dons.exception.RegleMetierException;
import ma.emsi.madrassa.dons.exception.RessourceIntrouvableException;
import ma.emsi.madrassa.dons.repository.AffectationRepository;
import ma.emsi.madrassa.dons.repository.OperationDistributionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opérations de distribution (RM-07) : création, regroupement d'affectations
 * acceptées de structures différentes, transitions PLANIFIEE → EN_COURS →
 * CLOTUREE (RM-09 : aucune réactivation). Rôle COORDINATEUR requis.
 */
@Service
public class OperationService {

    private static final Set<StatutAffectation> STATUTS_TERMINAUX =
            Set.of(StatutAffectation.RECUE, StatutAffectation.REFUSEE, StatutAffectation.ANNULEE);

    private final OperationDistributionRepository operationRepository;
    private final AffectationRepository affectationRepository;
    private final AuditEvenementPublisher auditPublisher;

    public OperationService(
            OperationDistributionRepository operationRepository,
            AffectationRepository affectationRepository,
            AuditEvenementPublisher auditPublisher) {
        this.operationRepository = operationRepository;
        this.affectationRepository = affectationRepository;
        this.auditPublisher = auditPublisher;
    }

    @Transactional
    public OperationResponse creer(OperationCreationRequest request, UtilisateurCourant utilisateur) {
        DonService.exigerRole(utilisateur, "COORDINATEUR");
        Instant maintenant = Instant.now();
        OperationDistribution operation = OperationDistribution.builder()
                .id(UUID.randomUUID())
                .reference("OP-" + maintenant.getEpochSecond() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .coordinateurId(utilisateur.id())
                .statut(StatutOperation.PLANIFIEE)
                .datePrevue(request.datePrevue())
                .notes(request.notes())
                .dateCreation(maintenant)
                .dateModification(maintenant)
                .build();
        OperationDistribution enregistree = operationRepository.save(operation);
        auditPublisher.publier(
                utilisateur.id(),
                "OPERATION_CREEE",
                "OPERATION",
                enregistree.getId().toString(),
                "reference=" + enregistree.getReference());
        return OperationResponse.of(enregistree, List.of());
    }

    /** Regroupe des affectations acceptées (RM-07) ; passe leur statut en collecte. */
    @Transactional
    public OperationResponse ajouterAffectations(
            UUID operationId, AjoutAffectationsRequest request, UtilisateurCourant utilisateur) {
        DonService.exigerRole(utilisateur, "COORDINATEUR");
        OperationDistribution operation = operationIntrouvableOu(operationId);
        if (operation.getStatut() == StatutOperation.CLOTUREE) {
            throw new ConflitMetierException("Opération clôturée : ajout impossible (RM-09)");
        }
        Instant maintenant = Instant.now();
        for (UUID affectationId : request.affectationIds()) {
            Affectation affectation = affectationRepository
                    .findById(affectationId)
                    .orElseThrow(() -> new RessourceIntrouvableException(
                            "Affectation introuvable : " + affectationId));
            if (affectation.getOperationId() != null
                    && !affectation.getOperationId().equals(operationId)) {
                throw new ConflitMetierException(
                        "Affectation déjà regroupée dans une autre opération : " + affectationId);
            }
            if (affectation.getDecision() != DecisionAffectation.ACCEPTEE
                    && affectation.getDecision() != DecisionAffectation.PARTIELLEMENT_ACCEPTEE) {
                throw new RegleMetierException(
                        "Seules les affectations acceptées peuvent être regroupées (RM-07) : "
                                + affectationId + " est " + affectation.getDecision());
            }
            affectation.setOperationId(operationId);
            affectation.setStatut(StatutAffectation.EN_COLLECTE);
            affectation.setDateModification(maintenant);
            affectationRepository.save(affectation);
        }
        operation.setDateModification(maintenant);
        OperationDistribution enregistree = operationRepository.save(operation);
        auditPublisher.publier(
                utilisateur.id(),
                "OPERATION_STATUT_MODIFIE",
                "OPERATION",
                enregistree.getId().toString(),
                "affectationsAjoutees=" + request.affectationIds().size());
        return detail(enregistree);
    }

    /** Avance le statut ; la clôture exige toutes les affectations terminées (RM-09). */
    @Transactional
    public OperationResponse changerStatut(
            UUID operationId, OperationStatutRequest request, UtilisateurCourant utilisateur) {
        DonService.exigerRole(utilisateur, "COORDINATEUR");
        OperationDistribution operation = operationIntrouvableOu(operationId);
        StatutOperation cible = request.statut();
        StatutOperation actuel = operation.getStatut();

        boolean transitionAutorisee =
                (actuel == StatutOperation.PLANIFIEE && cible == StatutOperation.EN_COURS)
                        || (actuel == StatutOperation.EN_COURS && cible == StatutOperation.CLOTUREE)
                        || (actuel == StatutOperation.PLANIFIEE && cible == StatutOperation.CLOTUREE);
        if (!transitionAutorisee) {
            throw new ConflitMetierException(
                    "Transition interdite : " + actuel + " → " + cible + " (RM-09)");
        }
        if (cible == StatutOperation.CLOTUREE) {
            List<Affectation> groupees = affectationRepository.findByOperationId(operationId);
            boolean toutesTerminees = groupees.stream()
                    .allMatch(a -> STATUTS_TERMINAUX.contains(a.getStatut()));
            if (!toutesTerminees) {
                throw new ConflitMetierException(
                        "Clôture impossible : des affectations ne sont pas terminées (RM-09)");
            }
            operation.setDateCloture(Instant.now());
        }
        operation.setStatut(cible);
        operation.setDateModification(Instant.now());
        OperationDistribution enregistree = operationRepository.save(operation);

        auditPublisher.publier(
                utilisateur.id(),
                cible == StatutOperation.CLOTUREE ? "OPERATION_CLOTUREE" : "OPERATION_STATUT_MODIFIE",
                "OPERATION",
                enregistree.getId().toString(),
                "statut=" + cible);
        return detail(enregistree);
    }

    @Transactional(readOnly = true)
    public OperationResponse getParId(UUID operationId, UtilisateurCourant utilisateur) {
        exigerAccesLecture(utilisateur);
        return detail(operationIntrouvableOu(operationId));
    }

    @Transactional(readOnly = true)
    public PageResponse<OperationResponse> lister(
            StatutOperation statut, UtilisateurCourant utilisateur, int page, int taille) {
        exigerAccesLecture(utilisateur);
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.DESC, "dateCreation"));
        var operations = statut == null
                ? operationRepository.findAll(pageable)
                : operationRepository.findByStatut(statut, pageable);
        return PageResponse.of(operations.map(op -> detail(op)));
    }

    private OperationResponse detail(OperationDistribution operation) {
        List<AffectationResponse> affectations = affectationRepository
                .findByOperationId(operation.getId()).stream()
                .map(AffectationResponse::of)
                .toList();
        return OperationResponse.of(operation, affectations);
    }

    /**
     * Lecture des opérations : coordinateur (pilotage RM-07) et représentant
     * (suivi de ses réceptions). Un donateur n'a pas accès au détail des
     * opérations — moindre privilège, revue sécurité Sprint 6.
     */
    private void exigerAccesLecture(UtilisateurCourant utilisateur) {
        if (!utilisateur.aRole("COORDINATEUR") && !utilisateur.aRole("REPRESENTANT")) {
            throw new AccesRefuseException("Accès à la liste/détail des opérations refusé");
        }
    }

    private OperationDistribution operationIntrouvableOu(UUID operationId) {
        return operationRepository
                .findById(operationId)
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Opération introuvable : " + operationId));
    }
}
