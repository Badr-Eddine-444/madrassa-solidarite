package ma.emsi.madrassa.dons.repository;

import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.ConfirmationReception;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConfirmationReceptionRepository extends JpaRepository<ConfirmationReception, UUID> {

    List<ConfirmationReception> findByAffectationIdOrderByDateReceptionAsc(UUID affectationId);

    /** Cumul reçu pour une affectation (RM-08). */
    @Query("select coalesce(sum(c.quantiteRecue), 0) from ConfirmationReception c where c.affectationId = :id")
    long sumQuantiteRecueByAffectation(@Param("id") UUID affectationId);

    /** Cumul reçu par besoin, pour la couverture interne (guide global §9). */
    @Query("""
            select coalesce(sum(c.quantiteRecue), 0) from ConfirmationReception c
            join Affectation a on a.id = c.affectationId
            where a.besoinId = :besoinId
            """)
    long sumQuantiteRecueByBesoin(@Param("besoinId") UUID besoinId);
}
