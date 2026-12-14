package ma.emsi.madrassa.dons.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import ma.emsi.madrassa.dons.audit.AuditEvenementPublisher;
import ma.emsi.madrassa.dons.client.BesoinsClient;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AnnulationRequest;
import ma.emsi.madrassa.dons.dto.DonCreationRequest;
import ma.emsi.madrassa.dons.entity.CategorieMateriel;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutDon;
import ma.emsi.madrassa.dons.exception.AccesRefuseException;
import ma.emsi.madrassa.dons.exception.ConflitMetierException;
import ma.emsi.madrassa.dons.exception.RessourceIntrouvableException;
import ma.emsi.madrassa.dons.exception.ServiceIndisponibleException;
import ma.emsi.madrassa.dons.repository.CategorieMaterielRepository;
import ma.emsi.madrassa.dons.repository.DonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests unitaires des règles métier des dons (RM-03, RM-06, RM-09, §7.2).
 * Le service-besoins est simulé (endpoint interne de Badr non encore livré).
 */
class DonServiceTest {

    private DonRepository donRepository;
    private CategorieMaterielRepository categorieRepository;
    private BesoinsClient besoinsClient;
    private AuditEvenementPublisher auditPublisher;
    private AffectationService affectationService;
    private DonService service;

    private final UUID donateurId = UUID.randomUUID();
    private final UtilisateurCourant donateur =
            new UtilisateurCourant(donateurId, Set.of("DONATEUR"));

    @BeforeEach
    void setup() {
        donRepository = mock(DonRepository.class);
        categorieRepository = mock(CategorieMaterielRepository.class);
        besoinsClient = mock(BesoinsClient.class);
        auditPublisher = mock(AuditEvenementPublisher.class);
        affectationService = mock(AffectationService.class);
        service = new DonService(
                donRepository, categorieRepository, besoinsClient, auditPublisher, affectationService);
        when(categorieRepository.findByCodeAndActifTrue("CAHIERS"))
                .thenReturn(Optional.of(new CategorieMateriel("CAHIERS", "Cahiers", "piece", true)));
        when(donRepository.save(any(Don.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void creerDonNonCible_succes_soldeEgalProposeEtAuditEmet() {
        var reponse =
                service.creer(
                        new DonCreationRequest("CAHIERS", 20, "piece", null, "Neufs"),
                        donateur);

        assertThat(reponse.statut()).isEqualTo(StatutDon.PROPOSE);
        assertThat(reponse.soldeDisponible()).isEqualTo(20);
        assertThat(reponse.donateurId()).isEqualTo(donateurId);
        verify(besoinsClient, never()).verifierBesoinExistant(any());
        verify(auditPublisher).publier(eq(donateurId), eq("DON_PROPOSE"), eq("DON"), anyString(), anyString());
    }

    @Test
    void creerDonCibleBesoinInexistant_refuse404() {
        UUID besoinId = UUID.randomUUID();
        doThrow(new RessourceIntrouvableException("Besoin ciblé introuvable : " + besoinId))
                .when(besoinsClient)
                .verifierBesoinExistant(besoinId);

        assertThatThrownBy(
                        () -> service.creer(
                                new DonCreationRequest("CAHIERS", 20, "piece", besoinId, null),
                                donateur))
                .isInstanceOf(RessourceIntrouvableException.class);
        verify(donRepository, never()).save(any());
    }

    @Test
    void creerDonCibleBesoinsIndisponible_refuse503() {
        UUID besoinId = UUID.randomUUID();
        doThrow(new ServiceIndisponibleException("service-besoins indisponible"))
                .when(besoinsClient)
                .verifierBesoinExistant(besoinId);

        assertThatThrownBy(
                        () -> service.creer(
                                new DonCreationRequest("CAHIERS", 20, "piece", besoinId, null),
                                donateur))
                .isInstanceOf(ServiceIndisponibleException.class);
        verify(donRepository, never()).save(any());
    }

    @Test
    void creerDonCategorieInconnue_refuse404() {
        assertThatThrownBy(
                        () -> service.creer(
                                new DonCreationRequest("INCONNUE", 5, "piece", null, null),
                                donateur))
                .isInstanceOf(RessourceIntrouvableException.class);
        verify(donRepository, never()).save(any());
    }

    @Test
    void creerDonSansRoleDonateur_refuse403() {
        var visiteur = new UtilisateurCourant(UUID.randomUUID(), Set.of());

        assertThatThrownBy(
                        () -> service.creer(
                                new DonCreationRequest("CAHIERS", 5, "piece", null, null),
                                visiteur))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void annulerParProprietaire_succesEtAuditEmette() {
        Don don = donPropose(donateurId);
        when(donRepository.findById(don.getId())).thenReturn(Optional.of(don));

        var reponse = service.annuler(don.getId(), new AnnulationRequest("Plus disponible"), donateur);

        assertThat(reponse.statut()).isEqualTo(StatutDon.ANNULE);
        assertThat(reponse.motifAnnulation()).isEqualTo("Plus disponible");
        assertThat(reponse.quantiteRecue()).isZero();
        verify(auditPublisher).publier(eq(donateurId), eq("DON_ANNULE"), eq("DON"), anyString(), anyString());
    }

    @Test
    void annulerParTiers_refuse403() {
        Don don = donPropose(donateurId);
        when(donRepository.findById(don.getId())).thenReturn(Optional.of(don));
        var autre = new UtilisateurCourant(UUID.randomUUID(), Set.of("DONATEUR"));

        assertThatThrownBy(
                        () -> service.annuler(don.getId(), new AnnulationRequest("x"), autre))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void annulerDeuxFois_refuse409() {
        Don don = donPropose(donateurId);
        don.setStatut(StatutDon.ANNULE);
        when(donRepository.findById(don.getId())).thenReturn(Optional.of(don));

        assertThatThrownBy(
                        () -> service.annuler(don.getId(), new AnnulationRequest("x"), donateur))
                .isInstanceOf(ConflitMetierException.class);
    }

    @Test
    void annulerDonIntrouvable_refuse404() {
        UUID inexistant = UUID.randomUUID();
        when(donRepository.findById(inexistant)).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () -> service.annuler(inexistant, new AnnulationRequest("x"), donateur))
                .isInstanceOf(RessourceIntrouvableException.class);
    }

    private Don donPropose(UUID proprieitaire) {
        return Don.builder()
                .id(UUID.randomUUID())
                .donateurId(proprieitaire)
                .categorieCode("CAHIERS")
                .quantiteProposee(20)
                .quantiteAcceptee(0)
                .quantiteAffectee(0)
                .quantiteRecue(0)
                .unite("piece")
                .statut(StatutDon.PROPOSE)
                .dateCreation(Instant.now())
                .build();
    }
}
