package ma.emsi.madrassa.dons.repository;

import java.util.UUID;
import ma.emsi.madrassa.dons.entity.Don;
import ma.emsi.madrassa.dons.entity.StatutDon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DonRepository extends JpaRepository<Don, UUID> {

    Page<Don> findByDonateurId(UUID donateurId, Pageable pageable);

    Page<Don> findByDonateurIdAndStatut(UUID donateurId, StatutDon statut, Pageable pageable);

    /** Offres non ciblées encore disponibles (solde > 0), pour le coordinateur (RM-03). */
    @Query("""
            select d from Don d
            where d.besoinCibleId is null
              and d.statut = :statut
              and d.quantiteAffectee < d.quantiteProposee
            """)
    Page<Don> findNonCiblesDisponibles(@Param("statut") StatutDon statut, Pageable pageable);
}
