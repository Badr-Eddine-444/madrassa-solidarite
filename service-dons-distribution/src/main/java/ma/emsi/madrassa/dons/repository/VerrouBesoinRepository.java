package ma.emsi.madrassa.dons.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.VerrouBesoin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VerrouBesoinRepository extends JpaRepository<VerrouBesoin, UUID> {

    /**
     * Crée la ligne de contrôle du besoin si absente (atomique en base,
     * sans conflit si deux threads l'insèrent simultanément).
     */
    @Modifying
    @Query(nativeQuery = true, value = "insert into verrou_besoin (besoin_id, date_creation) values (:besoinId, now()) on conflict (besoin_id) do nothing")
    void insertIfAbsent(@Param("besoinId") UUID besoinId);

    /**
     * Verrou pessimiste sur la ligne de contrôle du besoin : sérialise les
     * créations d'affectations concurrentes sur le même besoin (RM-06).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from VerrouBesoin v where v.besoinId = :besoinId")
    Optional<VerrouBesoin> findByBesoinIdForUpdate(@Param("besoinId") UUID besoinId);
}
