package ma.emsi.madrassa.dons.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AjoutAffectationsRequest;
import ma.emsi.madrassa.dons.dto.OperationStatutRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;

/** Tests unitaires des opérations de distribution (RM-07, RM-09). */
class OperationServiceTest {

    private OperationDistributionRepository operationRepository;
    private AffectationRepository affectationRepository;
    private AuditEvenementPublisher auditPublisher;
    private OperationService service;

    private final UtilisateurCourant coordinateur =
            new UtilisateurCourant(UUID.randomUUID(), Set.of("COORDINATEUR"));

    @BeforeEach
    void setup() {
        operationRepository = mock(OperationDistributionRepository.class);
        affectationRepository = mock(AffectationRepository.class);
        auditPublisher = mock(AuditEvenementPublisher.class);
        service = new OperationService(operationRepository, affectationRepository, auditPublisher);
        when(operationRepository.save(any(OperationDistribution.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(affectationRepository.save(any(Affectation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void creer_succes_planifieeEtAudit() {
        var reponse = service.creer(new ma.emsi.madrassa.dons.dto.OperationCreationRequest(null, null), coordinateur);

        assertThat(reponse.statut()).isEqualTo(StatutOperation.PLANIFIEE);
        assertThat(reponse.reference()).startsWith("OP-");
        verify(auditPublisher).publier(
                eq(coordinateur.id()), eq("OPERATION_CREEE"), eq("OPERATION"), anyString(), anyString());
    }

    @Test
    void creer_sansRoleCoordinateur_refuse403() {
        var donateur = new UtilisateurCourant(UUID.randomUUID(), Set.of("DONATEUR"));
        assertThatThrownBy(() -> service.creer(
                        new ma.emsi.madrassa.dons.dto.OperationCreationRequest(null, null), donateur))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void ajouterAffectations_accepteesPasseEnCollecte_RM07() {
        OperationDistribution op = operation(StatutOperation.PLANIFIEE);
        Affectation a = affectationAcceptee();
        brancher(op, a);

        var reponse = service.ajouterAffectations(
                op.getId(), new AjoutAffectationsRequest(List.of(a.getId())), coordinateur);

        assertThat(a.getOperationId()).isEqualTo(op.getId());
        assertThat(a.getStatut()).isEqualTo(StatutAffectation.EN_COLLECTE);
        assertThat(reponse.affectations()).hasSize(1);
    }

    @Test
    void ajouterAffectations_nonAcceptee_refuse422() {
        OperationDistribution op = operation(StatutOperation.PLANIFIEE);
        Affectation a = affectationAcceptee();
        a.setDecision(DecisionAffectation.EN_ATTENTE);
        brancher(op, a);

        assertThatThrownBy(() -> service.ajouterAffectations(
                        op.getId(), new AjoutAffectationsRequest(List.of(a.getId())), coordinateur))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void ajouterAffectations_dejaRegroupeeAilleurs_refuse409() {
        OperationDistribution op = operation(StatutOperation.PLANIFIEE);
        Affectation a = affectationAcceptee();
        a.setOperationId(UUID.randomUUID());
        brancher(op, a);

        assertThatThrownBy(() -> service.ajouterAffectations(
                        op.getId(), new AjoutAffectationsRequest(List.of(a.getId())), coordinateur))
                .isInstanceOf(ConflitMetierException.class);
    }

    @Test
    void changerStatut_transitionsValidesEtCloture() {
        OperationDistribution op = operation(StatutOperation.PLANIFIEE);
        brancher(op, affectationAcceptee());
        when(affectationRepository.findByOperationId(op.getId())).thenReturn(List.of());

        var enCours = service.changerStatut(
                op.getId(), new OperationStatutRequest(StatutOperation.EN_COURS), coordinateur);
        assertThat(enCours.statut()).isEqualTo(StatutOperation.EN_COURS);

        var cloturee = service.changerStatut(
                op.getId(), new OperationStatutRequest(StatutOperation.CLOTUREE), coordinateur);
        assertThat(cloturee.statut()).isEqualTo(StatutOperation.CLOTUREE);
        assertThat(cloturee.dateCloture()).isNotNull();
        verify(auditPublisher).publier(
                eq(coordinateur.id()), eq("OPERATION_CLOTUREE"), eq("OPERATION"), anyString(), anyString());
    }

    @Test
    void changerStatut_retourArriere_refuse409_RM09() {
        OperationDistribution op = operation(StatutOperation.EN_COURS);
        brancher(op, affectationAcceptee());

        assertThatThrownBy(() -> service.changerStatut(
                        op.getId(), new OperationStatutRequest(StatutOperation.PLANIFIEE), coordinateur))
                .isInstanceOf(ConflitMetierException.class);
    }

    @Test
    void changerStatut_clotureAvecAffectationNonTerminee_refuse409() {
        OperationDistribution op = operation(StatutOperation.EN_COURS);
        brancher(op, affectationAcceptee());
        Affectation enCollecte = affectationAcceptee();
        enCollecte.setStatut(StatutAffectation.EN_COLLECTE);
        when(affectationRepository.findByOperationId(op.getId())).thenReturn(List.of(enCollecte));

        assertThatThrownBy(() -> service.changerStatut(
                        op.getId(), new OperationStatutRequest(StatutOperation.CLOTUREE), coordinateur))
                .isInstanceOf(ConflitMetierException.class);
    }

    @Test
    void operationIntrouvable_refuse404() {
        UUID inconnu = UUID.randomUUID();
        when(operationRepository.findById(inconnu)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getParId(inconnu, coordinateur))
                .isInstanceOf(RessourceIntrouvableException.class);
        verify(affectationRepository, never()).save(any());
    }

    @Test
    void lectureOperations_parDonateur_refuse403() {
        // Revue sécurité Sprint 6 : les lectures d'opérations ne sont pas publiques.
        var donateur = new UtilisateurCourant(UUID.randomUUID(), Set.of("DONATEUR"));
        assertThatThrownBy(() -> service.lister(null, donateur, 0, 20))
                .isInstanceOf(AccesRefuseException.class);
        assertThatThrownBy(() -> service.getParId(UUID.randomUUID(), donateur))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void lectureOperations_parRepresentantAutorise() {
        var representant = new UtilisateurCourant(UUID.randomUUID(), Set.of("REPRESENTANT"));
        when(operationRepository.findAll(org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));
        assertThat(service.lister(null, representant, 0, 20).totalElements()).isZero();
    }

    // ---- Helpers ----

    private OperationDistribution operation(StatutOperation statut) {
        Instant now = Instant.now();
        return OperationDistribution.builder()
                .id(UUID.randomUUID())
                .reference("OP-TEST")
                .coordinateurId(coordinateur.id())
                .statut(statut)
                .dateCreation(now)
                .dateModification(now)
                .build();
    }

    private Affectation affectationAcceptee() {
        Instant now = Instant.now();
        return Affectation.builder()
                .id(UUID.randomUUID())
                .donId(UUID.randomUUID())
                .besoinId(UUID.randomUUID())
                .structureId(UUID.randomUUID())
                .quantiteAffectee(15)
                .quantiteAcceptee(15)
                .decision(DecisionAffectation.ACCEPTEE)
                .statut(StatutAffectation.ACCEPTEE)
                .dateCreation(now)
                .dateModification(now)
                .build();
    }

    private void brancher(OperationDistribution op, Affectation a) {
        when(operationRepository.findById(op.getId())).thenReturn(Optional.of(op));
        when(affectationRepository.findById(a.getId())).thenReturn(Optional.of(a));
        when(affectationRepository.findByOperationId(op.getId())).thenReturn(List.of(a));
    }
}
