package ma.emsi.madrassa.dons.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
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
import ma.emsi.madrassa.dons.client.BesoinInterne;
import ma.emsi.madrassa.dons.client.BesoinsClient;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AffectationCreationRequest;
import ma.emsi.madrassa.dons.dto.DecisionRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests unitaires des affectations (RM-04, RM-05, RM-06, RM-11).
 * BesoinsClient simulé (endpoint interne de Badr modélisé par BesoinInterne).
 */
class AffectationServiceTest {

    private AffectationRepository affectationRepository;
    private DonRepository donRepository;
    private BesoinsClient besoinsClient;
    private AuditEvenementPublisher auditPublisher;
    private AffectationService service;
    private final java.util.List<Affectation> affectationsEnBase = new java.util.ArrayList<>();

    private final UUID structureId = UUID.randomUUID();
    private final UUID besoinId = UUID.randomUUID();
    private final UtilisateurCourant coordinateur =
            new UtilisateurCourant(UUID.randomUUID(), Set.of("COORDINATEUR"));
    private final UtilisateurCourant representant =
            new UtilisateurCourant(UUID.randomUUID(), Set.of("REPRESENTANT"), structureId);

    @BeforeEach
    void setup() {
        affectationRepository = mock(AffectationRepository.class);
        donRepository = mock(DonRepository.class);
        besoinsClient = mock(BesoinsClient.class);
        auditPublisher = mock(AuditEvenementPublisher.class);
        var confirmationRepository =
                mock(ma.emsi.madrassa.dons.repository.ConfirmationReceptionRepository.class);
        var verrouBesoinRepository =
                mock(ma.emsi.madrassa.dons.repository.VerrouBesoinRepository.class);
        var receptionService = new ReceptionService(
                affectationRepository, confirmationRepository, donRepository, auditPublisher,
                mock(ma.emsi.madrassa.dons.audit.IndicateurPublisher.class));
        var structuresClient = mock(ma.emsi.madrassa.dons.client.StructuresClient.class);
        var categorieRepository = mock(ma.emsi.madrassa.dons.repository.CategorieMaterielRepository.class);
        // RM-01 + RM-11 : structure validée, libellé « Cahiers » pour le code CAHIERS.
        doNothing().when(structuresClient).exigerStructureValidee(any());
        var categorieCahiers = new ma.emsi.madrassa.dons.entity.CategorieMateriel();
        categorieCahiers.setCode("CAHIERS");
        categorieCahiers.setLibelle("Cahiers");
        categorieCahiers.setUniteReference("piece");
        categorieCahiers.setActif(true);
        var categorieRepoMock = categorieRepository;
        when(categorieRepoMock.findByCodeAndActifTrue("CAHIERS")).thenReturn(Optional.of(categorieCahiers));
        when(confirmationRepository.sumQuantiteRecueByAffectation(any())).thenReturn(0L);
        when(confirmationRepository.sumQuantiteRecueByBesoin(any())).thenReturn(0L);
        doNothing().when(verrouBesoinRepository).insertIfAbsent(any());
        when(verrouBesoinRepository.findByBesoinIdForUpdate(any()))
                .thenAnswer(inv -> Optional.of(ma.emsi.madrassa.dons.entity.VerrouBesoin.builder()
                        .besoinId(inv.getArgument(0, UUID.class))
                        .dateCreation(java.time.Instant.now())
                        .build()));
        service = new AffectationService(
                affectationRepository, donRepository, confirmationRepository,
                verrouBesoinRepository, besoinsClient, structuresClient,
                categorieRepository, auditPublisher, receptionService);

        affectationsEnBase.clear();
        when(affectationRepository.save(any(Affectation.class)))
                .thenAnswer(inv -> {
                    Affectation a = inv.getArgument(0);
                    affectationsEnBase.add(a);
                    return a;
                });
        when(donRepository.save(any(Don.class))).thenAnswer(inv -> inv.getArgument(0));
        when(affectationRepository.findByDonIdAndStatutNotIn(any(), anyCollection()))
                .thenAnswer(inv -> new java.util.ArrayList<>(affectationsEnBase));
        when(affectationRepository.sumQuantiteReserveeByBesoin(eq(besoinId), any(), any()))
                .thenReturn(0L);
        when(affectationRepository.sumQuantiteAccepteeByBesoin(eq(besoinId), anyCollection()))
                .thenReturn(0L);
        when(besoinsClient.getBesoin(besoinId))
                .thenReturn(new BesoinInterne(
                        besoinId, structureId, 1, "Cahiers", "Cahiers pour l'école",
                        30, "piece", "PUBLIE"));
    }

    // ---- Création ----

    @Test
    void creerAffectation_succes_recopieStructureEtMetAJourDon() {
        Don don = don(20, 0);
        when(donRepository.findByIdForUpdate(don.getId())).thenReturn(Optional.of(don));

        var reponse = service.creer(
                new AffectationCreationRequest(don.getId(), besoinId, 15), coordinateur);

        assertThat(reponse.structureId()).isEqualTo(structureId);
        assertThat(reponse.decision()).isEqualTo(DecisionAffectation.EN_ATTENTE);
        assertThat(reponse.statut()).isEqualTo(StatutAffectation.PROPOSEE);
        assertThat(don.getQuantiteAffectee()).isEqualTo(15);
        assertThat(don.getStatut()).isEqualTo(StatutDon.PARTIELLEMENT_AFFECTE);
        verify(auditPublisher).publier(
                eq(coordinateur.id()), eq("AFFECTATION_CREEE"), eq("AFFECTATION"),
                anyString(), anyString());
    }

    @Test
    void creerAffectation_sansRoleCoordinateur_refuse403() {
        var donateur = new UtilisateurCourant(UUID.randomUUID(), Set.of("DONATEUR"));
        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(UUID.randomUUID(), besoinId, 5), donateur))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void creerAffectation_donIntrouvable_refuse404() {
        UUID inconnu = UUID.randomUUID();
        when(donRepository.findByIdForUpdate(inconnu)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(inconnu, besoinId, 5), coordinateur))
                .isInstanceOf(RessourceIntrouvableException.class);
    }

    @Test
    void creerAffectation_donAnnule_refuse422() {
        Don don = don(20, 0);
        don.setStatut(StatutDon.ANNULE);
        when(donRepository.findByIdForUpdate(don.getId())).thenReturn(Optional.of(don));

        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(don.getId(), besoinId, 5), coordinateur))
                .isInstanceOf(RegleMetierException.class);
        verify(affectationRepository, never()).save(any());
    }

    @Test
    void creerAffectation_categorieIncompatible_refuse422_RM11() {
        Don don = don(20, 0);
        when(donRepository.findByIdForUpdate(don.getId())).thenReturn(Optional.of(don));
        when(besoinsClient.getBesoin(besoinId)).thenReturn(
                new BesoinInterne(besoinId, structureId, 2, "Livres", "Livres", 30, "piece", "PUBLIE"));

        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(don.getId(), besoinId, 5), coordinateur))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void creerAffectation_uniteIncompatible_refuse422_RM11() {
        Don don = don(20, 0);
        when(donRepository.findByIdForUpdate(don.getId())).thenReturn(Optional.of(don));
        when(besoinsClient.getBesoin(besoinId)).thenReturn(
                new BesoinInterne(besoinId, structureId, 1, "Cahiers", "Cahiers", 30, "boite", "PUBLIE"));

        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(don.getId(), besoinId, 5), coordinateur))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void creerAffectation_quantiteSuperieureSoldeDon_refuse409_RM06() {
        Don don = don(10, 8); // solde = 2
        when(donRepository.findByIdForUpdate(don.getId())).thenReturn(Optional.of(don));

        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(don.getId(), besoinId, 5), coordinateur))
                .isInstanceOf(QuantiteDepasseeException.class);
        verify(affectationRepository, never()).save(any());
    }

    @Test
    void creerAffectation_quantiteSuperieureResiduelBesoin_refuse409_RM06() {
        Don don = don(50, 0);
        when(donRepository.findByIdForUpdate(don.getId())).thenReturn(Optional.of(don));
        when(affectationRepository.sumQuantiteReserveeByBesoin(eq(besoinId), any(), any()))
                .thenReturn(25L); // résiduel = 30 - 25 = 5

        assertThatThrownBy(() -> service.creer(
                        new AffectationCreationRequest(don.getId(), besoinId, 10), coordinateur))
                .isInstanceOf(QuantiteDepasseeException.class);
    }

    // ---- Décision ----

    @Test
    void decider_accepteeTotale_succes() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);

        var reponse = service.decider(
                a.getId(),
                new DecisionRequest(DecisionAffectation.ACCEPTEE, null, null),
                representant);

        assertThat(reponse.decision()).isEqualTo(DecisionAffectation.ACCEPTEE);
        assertThat(reponse.quantiteAcceptee()).isEqualTo(15);
        assertThat(reponse.statut()).isEqualTo(StatutAffectation.ACCEPTEE);
        assertThat(reponse.decidePar()).isEqualTo(representant.id());
        verify(auditPublisher).publier(
                eq(representant.id()), eq("AFFECTATION_ACCEPTEE"), eq("AFFECTATION"),
                anyString(), anyString());
    }

    @Test
    void decider_accepteePartielle_succes() {
        Affectation a = affectationProposee(20);
        brancherDecision(a);

        var reponse = service.decider(
                a.getId(),
                new DecisionRequest(DecisionAffectation.PARTIELLEMENT_ACCEPTEE, 15, null),
                representant);

        assertThat(reponse.decision()).isEqualTo(DecisionAffectation.PARTIELLEMENT_ACCEPTEE);
        assertThat(reponse.quantiteAcceptee()).isEqualTo(15);
    }

    @Test
    void decider_refus_succesSansMotif_refuse422() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.REFUSEE, null, "  "),
                        representant))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void decider_refusAvecMotif_succesQuantiteZero() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);

        var reponse = service.decider(
                a.getId(),
                new DecisionRequest(DecisionAffectation.REFUSEE, null, "Quantité déjà couverte"),
                representant);

        assertThat(reponse.decision()).isEqualTo(DecisionAffectation.REFUSEE);
        assertThat(reponse.quantiteAcceptee()).isZero();
        assertThat(reponse.statut()).isEqualTo(StatutAffectation.REFUSEE);
    }

    @Test
    void decider_autreStructure_refuse403_RM04() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);
        var autreRepresentant = new UtilisateurCourant(
                UUID.randomUUID(), Set.of("REPRESENTANT"), UUID.randomUUID());

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.ACCEPTEE, null, null),
                        autreRepresentant))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void decider_dejaDecidee_refuse409_RM09() {
        Affectation a = affectationProposee(15);
        a.setDecision(DecisionAffectation.ACCEPTEE);
        brancherDecision(a);

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.REFUSEE, null, "motif"),
                        representant))
                .isInstanceOf(ConflitMetierException.class);
    }

    @Test
    void decider_quantiteSuperieureAffectee_refuse409_RM04() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.PARTIELLEMENT_ACCEPTEE, 16, null),
                        representant))
                .isInstanceOf(QuantiteDepasseeException.class);
    }

    @Test
    void decider_partielleSansQuantite_refuse422() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.PARTIELLEMENT_ACCEPTEE, null, null),
                        representant))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void decider_totaleAvecQuantiteInferieure_refuse422() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.ACCEPTEE, 10, null),
                        representant))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void decider_residuelBesoinDepasse_refuse409_RM06() {
        Affectation a = affectationProposee(20);
        brancherDecision(a);
        // 25 déjà acceptées ailleurs sur le même besoin de 30 : résiduel = 5.
        when(affectationRepository.sumQuantiteAccepteeByBesoin(eq(besoinId), anyCollection()))
                .thenReturn(25L);

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.PARTIELLEMENT_ACCEPTEE, 10, null),
                        representant))
                .isInstanceOf(QuantiteDepasseeException.class);
    }

    @Test
    void decider_sansStructure_refuse403() {
        Affectation a = affectationProposee(15);
        brancherDecision(a);
        var sansStructure = new UtilisateurCourant(UUID.randomUUID(), Set.of("REPRESENTANT"));

        assertThatThrownBy(() -> service.decider(
                        a.getId(),
                        new DecisionRequest(DecisionAffectation.ACCEPTEE, null, null),
                        sansStructure))
                .isInstanceOf(AccesRefuseException.class);
    }

    // ---- Couvertures (endpoint interne pour Badr) ----

    @Test
    void couvertures_sommeAcceptees() {
        UUID autreBesoin = UUID.randomUUID();
        when(affectationRepository.sumQuantiteAccepteeByBesoin(eq(besoinId), anyCollection()))
                .thenReturn(15L);
        when(affectationRepository.sumQuantiteAccepteeByBesoin(eq(autreBesoin), anyCollection()))
                .thenReturn(0L);

        var resultats = service.couvertures(List.of(besoinId, autreBesoin));

        assertThat(resultats).hasSize(2);
        assertThat(resultats.get(0).quantiteAccepteeTotale()).isEqualTo(15);
        assertThat(resultats.get(1).quantiteAccepteeTotale()).isZero();
    }

    // ---- Helpers ----

    private Don don(int proposee, int affectee) {
        return Don.builder()
                .id(UUID.randomUUID())
                .donateurId(UUID.randomUUID())
                .categorieCode("CAHIERS")
                .quantiteProposee(proposee)
                .quantiteAcceptee(0)
                .quantiteAffectee(affectee)
                .quantiteRecue(0)
                .unite("piece")
                .statut(StatutDon.PROPOSE)
                .dateCreation(Instant.now())
                .build();
    }

    private Affectation affectationProposee(int quantite) {
        return Affectation.builder()
                .id(UUID.randomUUID())
                .donId(UUID.randomUUID())
                .besoinId(besoinId)
                .structureId(structureId)
                .quantiteAffectee(quantite)
                .decision(DecisionAffectation.EN_ATTENTE)
                .statut(StatutAffectation.PROPOSEE)
                .dateCreation(Instant.now())
                .dateModification(Instant.now())
                .build();
    }

    private void brancherDecision(Affectation a) {
        when(affectationRepository.findById(a.getId())).thenReturn(Optional.of(a));
        Don don = don(30, a.getQuantiteAffectee());
        don.setId(a.getDonId());
        when(donRepository.findById(a.getDonId())).thenReturn(Optional.of(don));
    }
}
