package ma.emsi.madrassa.audit.service;

import java.time.Instant;
import java.util.UUID;
import ma.emsi.madrassa.audit.dto.EvenementAuditRequest;
import ma.emsi.madrassa.audit.dto.EvenementAuditResponse;
import ma.emsi.madrassa.audit.dto.PageResponse;
import ma.emsi.madrassa.audit.entity.EvenementAudit;
import ma.emsi.madrassa.audit.repository.EvenementAuditRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Journal d'audit append-only (RM-12) : ingestion idempotente par l'id de
 * l'événement fourni par l'émetteur, consultation paginée avec filtres.
 * Aucune méthode de modification ni de suppression n'existe ici.
 */
@Service
public class AuditService {

    private final EvenementAuditRepository repository;

    public AuditService(EvenementAuditRepository repository) {
        this.repository = repository;
    }

    /**
     * Ingère un événement. Si l'id existe déjà, l'événement existant est
     * retourné sans duplication (idempotence, guide global §9).
     */
    @Transactional
    public EvenementAuditResponse ingerer(EvenementAuditRequest request) {
        UUID idEffectif = request.idEffectif();
        return repository
                .findById(idEffectif)
                .map(EvenementAuditResponse::of)
                .orElseGet(
                        () -> {
                            EvenementAudit evenement =
                                    EvenementAudit.builder()
                                            .id(idEffectif)
                                            .sourceService(request.sourceService())
                                            .acteurId(request.acteurId())
                                            .action(request.action())
                                            .cibleType(request.cibleType())
                                            .cibleId(request.cibleId())
                                            .details(request.details())
                                            .horodatage(
                                                    request.horodatage() != null
                                                            ? request.horodatage()
                                                            : Instant.now())
                                            .build();
                            try {
                                return EvenementAuditResponse.of(repository.save(evenement));
                            } catch (DataIntegrityViolationException concurrent) {
                                // Course entre deux envois du même événement :
                                // la clé primaire tranche, on relit l'existant.
                                return repository
                                        .findById(idEffectif)
                                        .map(EvenementAuditResponse::of)
                                        .orElseThrow(() -> concurrent);
                            }
                        });
    }

    /** Consultation filtrée (action, cible, acteur, période), paginée. */
    @Transactional(readOnly = true)
    public PageResponse<EvenementAuditResponse> consulter(
            String action,
            String cibleType,
            String cibleId,
            UUID acteurId,
            Instant debut,
            Instant fin,
            int page,
            int taille) {
        Specification<EvenementAudit> spec =
                (root, query, cb) -> cb.conjunction();
        if (action != null && !action.isBlank()) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("action"), action));
        }
        if (cibleType != null && !cibleType.isBlank()) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("cibleType"), cibleType));
        }
        if (cibleId != null && !cibleId.isBlank()) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("cibleId"), cibleId));
        }
        if (acteurId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("acteurId"), acteurId));
        }
        if (debut != null) {
            spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("horodatage"), debut));
        }
        if (fin != null) {
            spec = spec.and((r, q, cb) -> cb.lessThanOrEqualTo(r.get("horodatage"), fin));
        }
        var pageable = PageRequest.of(page, taille, Sort.by(Sort.Direction.DESC, "horodatage"));
        Page<EvenementAudit> resultats = repository.findAll(spec, pageable);
        return PageResponse.of(resultats.map(EvenementAuditResponse::of));
    }
}
