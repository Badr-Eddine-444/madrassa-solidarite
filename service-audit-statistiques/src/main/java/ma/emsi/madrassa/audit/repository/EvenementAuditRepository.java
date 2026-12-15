package ma.emsi.madrassa.audit.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.audit.entity.EvenementAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EvenementAuditRepository
        extends JpaRepository<EvenementAudit, UUID>, JpaSpecificationExecutor<EvenementAudit> {

    Page<EvenementAudit> findByHorodatageBetween(Instant debut, Instant fin, Pageable pageable);

    /** Événements d'une action, ordre chronologique (recalcul des indicateurs F9). */
    List<EvenementAudit> findByActionOrderByHorodatageAsc(String action);
}
