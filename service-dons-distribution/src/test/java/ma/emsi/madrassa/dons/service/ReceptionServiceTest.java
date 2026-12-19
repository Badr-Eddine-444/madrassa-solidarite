package ma.emsi.madrassa.dons.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.audit.IndicateurPublisher;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.ReceptionRequest;
import ma.emsi.madrassa.dons.entity.Affectation;
import ma.emsi.madrassa.dons.entity.ConfirmationReception;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutAffectation;
import ma.emsi.madrassa.dons.entity.StatutDon;
import ma.emsi.madrassa.dons.exception.AccesRefuseException;
import ma.emsi.madrassa.dons.exception.ConflitMetierException;
import ma.emsi.madrassa.dons.exception.QuantiteDepasseeException;
import ma.emsi.madrassa.dons.exception.RegleMetierException;
import ma.emsi.madrassa.dons.repository.AffectationRepository;
import ma.emsi.madrassa.dons.repository.ConfirmationReceptionRepository;
import ma.emsi.madrassa.dons.repository.DonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests unitaires des réceptions (RM-08, §7.2 écarts, autorisations). */
class ReceptionServiceTest {

    private AffectationRepository affectationRepository;
    private ConfirmationReceptionRepository confirmationRepository;
    private DonRepository donRepository;
    private AuditEvenementPublisher auditPublisher;
    private ReceptionService service;

    private final UUID structureId = UUID.randomUUID();
    private final UtilisateurCourant representant =
            new UtilisateurCourant(UUID.randomUUID(), Set.of("REPRESENTANT"), structureId);
    private final AtomicLong cumulMock = new AtomicLong(0);

    @BeforeEach
    void setup() {
        affectationRepository = mock(AffectationRepository.class);
        confirmationRepository = mock(ConfirmationReceptionRepository.class);
        donRepository = mock(DonRepository.class);
        auditPublisher = mock(AuditEvenementPublisher.class);
        service = new ReceptionService(
                affectationRepository, confirmationRepository, donRepository, auditPublisher,
                mock(IndicateurPublisher.class));

        cumulMock.set(0);
        when(confirmationRepository.save(any(ConfirmationReception.class)))
                .thenAnswer(inv -> {
                    ConfirmationReception c = inv.getArgument(0);
                    cumulMock.addAndGet(c.getQuantiteRecue());
                    return c;
                });
        when(confirmationRepository.sumQuantiteRecueByAffectation(any()))
                .thenAnswer(inv -> cumulMock.get());
        when(affectationRepository.save(any(Affectation.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(donRepository.save(any(Don.class))).thenAnswer(inv -> inv.getArgument(0));
        when(affectationRepository.findByDonIdAndStatutNotIn(any(), anyCollection()))
                .thenReturn(List.of());
    }

    @Test
    void receptionPartielle_puisTotale_RM08() {
        Affectation a = affectationAcceptee(15);
        brancher(a, don(20));

        var partielle = service.confirmer(
                a.getId(),
                new ReceptionRequest(10, LocalDate.of(2026, 12, 20), true, null),
                representant);
        assertThat(partielle.cumulRecu()).isEqualTo(10);
        assertThat(partielle.soldeRestant()).isEqualTo(5);
        assertThat(a.getStatut()).isEqualTo(StatutAffectation.PARTIELLEMENT_RECUE);

        var totale = service.confirmer(
                a.getId(),
                new ReceptionRequest(5, LocalDate.of(2026, 12, 21), null, null),
                representant);
        assertThat(totale.cumulRecu()).isEqualTo(15);
        assertThat(totale.soldeRestant()).isZero();
        assertThat(a.getStatut()).isEqualTo(StatutAffectation.RECUE);
        verify(auditPublisher, org.mockito.Mockito.times(2)).publier(
                eq(representant.id()), eq("RECEPTION_CONFIRMEE"), eq("AFFECTATION"),
                anyString(), org.mockito.ArgumentMatchers.contains("categorie=CAHIERS"));
    }

    @Test
    void reception_cumulSuperieurAccepte_refuse409_RM08() {
        Affectation a = affectationAcceptee(15);
        brancher(a, don(20));
        cumulMock.set(10);

        assertThatThrownBy(() -> service.confirmer(
                        a.getId(),
                        new ReceptionRequest(10, LocalDate.now(), true, null),
                        representant))
                .isInstanceOf(QuantiteDepasseeException.class);
        verify(confirmationRepository, never()).save(any());
    }

    @Test
    void reception_ecartNonConforme_contesteeEtAuditEcart() {
        Affectation a = affectationAcceptee(15);
        brancher(a, don(20));

        var reponse = service.confirmer(
                a.getId(),
                new ReceptionRequest(10, LocalDate.now(), false, "150 cahiers au lieu de 200 annoncés"),
                representant);

        assertThat(reponse.conforme()).isFalse();
        assertThat(a.getStatut()).isEqualTo(StatutAffectation.CONTESTEE);
        verify(auditPublisher).publier(
                eq(representant.id()), eq("ECART_SIGNALE"), eq("AFFECTATION"), anyString(), anyString());
    }

    @Test
    void reception_ecartSansCommentaire_refuse422() {
        Affectation a = affectationAcceptee(15);
        brancher(a, don(20));

        assertThatThrownBy(() -> service.confirmer(
                        a.getId(),
                        new ReceptionRequest(10, LocalDate.now(), false, " "),
                        representant))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void reception_parCoordinateur_refuse403() {
        Affectation a = affectationAcceptee(15);
        brancher(a, don(20));
        var coordinateur = new UtilisateurCourant(UUID.randomUUID(), Set.of("COORDINATEUR"), structureId);

        assertThatThrownBy(() -> service.confirmer(
                        a.getId(),
                        new ReceptionRequest(5, LocalDate.now(), true, null),
                        coordinateur))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void reception_parAutreStructure_refuse403() {
        Affectation a = affectationAcceptee(15);
        brancher(a, don(20));
        var autre = new UtilisateurCourant(
                UUID.randomUUID(), Set.of("REPRESENTANT"), UUID.randomUUID());

        assertThatThrownBy(() -> service.confirmer(
                        a.getId(),
                        new ReceptionRequest(5, LocalDate.now(), true, null),
                        autre))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void reception_affectationNonAcceptee_refuse422() {
        Affectation a = affectationAcceptee(15);
        a.setDecision(DecisionAffectation.EN_ATTENTE);
        brancher(a, don(20));

        assertThatThrownBy(() -> service.confirmer(
                        a.getId(),
                        new ReceptionRequest(5, LocalDate.now(), true, null),
                        representant))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void reception_affectationAnnulee_refuse409() {
        Affectation a = affectationAcceptee(15);
        a.setStatut(StatutAffectation.ANNULEE);
        brancher(a, don(20));

        assertThatThrownBy(() -> service.confirmer(
                        a.getId(),
                        new ReceptionRequest(5, LocalDate.now(), true, null),
                        representant))
                .isInstanceOf(ConflitMetierException.class);
    }

    @Test
    void reception_concurrente_surMemeAffectation_uneSeuleReussit() throws Exception {        Affectation a = affectationAcceptee(10);
        brancher(a, don(20));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        AtomicInteger succes = new AtomicInteger();
        AtomicInteger conflits = new AtomicInteger();

        for (int i = 0; i < 2; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    service.confirmer(
                            a.getId(),
                            new ReceptionRequest(6, LocalDate.now(), true, null),
                            representant);
                    succes.incrementAndGet();
                } catch (QuantiteDepasseeException e) {
                    conflits.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
        pool.shutdown();

        // Le verrou pessimiste sur l'affectation garantit qu'une seule réception
        // de 6 passe (6 ≤ 10), l'autre échoue (6+6 > 10 — RM-08).
        assertThat(succes.get()).isEqualTo(1);
        assertThat(conflits.get()).isEqualTo(1);
    }

    @Test
    void historique_accesControles() {
        // Revue sécurité Sprint 6 : coordinateur autorisé, donateur propriétaire
        // autorisé, donateur sans lien refusé.
        Affectation a = affectationAcceptee(15);
        Don d = don(20);
        brancher(a, d);
        when(confirmationRepository.findByAffectationIdOrderByDateReceptionAsc(a.getId()))
                .thenReturn(List.of());

        var coordinateur = new UtilisateurCourant(UUID.randomUUID(), Set.of("COORDINATEUR"));
        assertThat(service.historique(a.getId(), coordinateur, 0, 20).totalElements()).isZero();

        var proprietaire =
                new UtilisateurCourant(d.getDonateurId(), Set.of("DONATEUR"));
        assertThat(service.historique(a.getId(), proprietaire, 0, 20).totalElements()).isZero();

        var etranger = new UtilisateurCourant(UUID.randomUUID(), Set.of("DONATEUR"));
        assertThatThrownBy(() -> service.historique(a.getId(), etranger, 0, 20))
                .isInstanceOf(AccesRefuseException.class);
    }

    // ---- Helpers ----

    private Affectation affectationAcceptee(int quantiteAcceptee) {
        Instant now = Instant.now();
        return Affectation.builder()
                .id(UUID.randomUUID())
                .donId(UUID.randomUUID())
                .besoinId(UUID.randomUUID())
                .structureId(structureId)
                .quantiteAffectee(quantiteAcceptee)
                .quantiteAcceptee(quantiteAcceptee)
                .decision(DecisionAffectation.ACCEPTEE)
                .statut(StatutAffectation.EN_COLLECTE)
                .dateCreation(now)
                .dateModification(now)
                .build();
    }

    private Don don(int proposee) {
        return Don.builder()
                .id(UUID.randomUUID())
                .donateurId(UUID.randomUUID())
                .categorieCode("CAHIERS")
                .quantiteProposee(proposee)
                .quantiteAcceptee(0)
                .quantiteAffectee(0)
                .quantiteRecue(0)
                .unite("piece")
                .statut(StatutDon.PARTIELLEMENT_AFFECTE)
                .dateCreation(Instant.now())
                .build();
    }

    private void brancher(Affectation a, Don d) {
        d.setId(a.getDonId());
        when(affectationRepository.findById(a.getId())).thenReturn(Optional.of(a));
        when(affectationRepository.findByIdForUpdate(a.getId())).thenReturn(Optional.of(a));
        when(donRepository.findById(a.getDonId())).thenReturn(Optional.of(d));
        when(affectationRepository.findByDonIdAndStatutNotIn(eq(a.getDonId()), anyCollection()))
                .thenReturn(List.of(a));
    }
}
