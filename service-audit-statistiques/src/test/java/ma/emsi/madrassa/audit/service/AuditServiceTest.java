package ma.emsi.madrassa.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import ma.emsi.madrassa.audit.dto.EvenementAuditRequest;
import ma.emsi.madrassa.audit.entity.EvenementAudit;
import ma.emsi.madrassa.audit.repository.EvenementAuditRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests unitaires : ingestion idempotente (guide global §9, RM-12). */
class AuditServiceTest {

    private EvenementAuditRepository repository;
    private AuditService service;

    @BeforeEach
    void setup() {
        repository = mock(EvenementAuditRepository.class);
        service = new AuditService(repository);
    }

    @Test
    void ingerationNouvelle_enregistreEtRetourne() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        when(repository.save(any(EvenementAudit.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        var reponse = service.ingerer(requete(id));

        assertThat(reponse.id()).isEqualTo(id);
        assertThat(reponse.action()).isEqualTo("DON_PROPOSE");
        verify(repository).save(any());
    }

    @Test
    void ingestionDoublon_memeIdAucuneDuplication() {
        UUID id = UUID.randomUUID();
        EvenementAudit existant = EvenementAudit.builder()
                .id(id)
                .sourceService("service-dons-distribution")
                .action("DON_PROPOSE")
                .cibleType("DON")
                .cibleId("abc")
                .horodatage(Instant.now())
                .build();
        when(repository.findById(id)).thenReturn(Optional.of(existant));

        var reponse = service.ingerer(requete(id));

        assertThat(reponse.id()).isEqualTo(id);
        assertThat(reponse.sourceService()).isEqualTo("service-dons-distribution");
        verify(repository, never()).save(any());
    }

    private EvenementAuditRequest requete(UUID id) {
        return new EvenementAuditRequest(
                id,
                "service-dons-distribution",
                UUID.randomUUID(),
                "DON_PROPOSE",
                "DON",
                "abc",
                "categorie=CAHIERS",
                Instant.now());
    }
}
