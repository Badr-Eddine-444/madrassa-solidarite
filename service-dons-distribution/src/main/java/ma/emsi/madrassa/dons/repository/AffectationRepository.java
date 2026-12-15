package ma.emsi.madrassa.dons.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.Affectation;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;
import ma.emsi.madrassa.dons.entity.StatutAffectation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AffectationRepository extends JpaRepository<Affectation, UUID> {

    /** Affectations actives d'un don (ni refusées ni annulées). */
    List<Affectation> findByDonIdAndStatutNotIn(UUID donId, Collection<StatutAffectation> statuts);

    /** Somme des quantités acceptées pour un besoin (couvertures actives). */
    @Query("""
            select coalesce(sum(a.quantiteAcceptee), 0) from Affectation a
            where a.besoinId = :besoinId
              and a.decision in :decisions
            """)
    long sumQuantiteAccepteeByBesoin(
            @Param("besoinId") UUID besoinId, @Param("decisions") Collection<DecisionAffectation> decisions);

    /** Somme des quantités réservées (proposées non refusées/annulées) pour un besoin. */
    @Query("""
            select coalesce(sum(a.quantiteAffectee), 0) from Affectation a
            where a.besoinId = :besoinId
              and a.decision <> :refusee
              and a.statut <> :annulee
            """)
    long sumQuantiteReserveeByBesoin(
            @Param("besoinId") UUID besoinId,
            @Param("refusee") DecisionAffectation refusee,
            @Param("annulee") StatutAffectation annulee);

    /** Affectations en attente de décision pour la structure du représentant. */
    Page<Affectation> findByStructureIdAndDecision(
            UUID structureId, DecisionAffectation decision, Pageable pageable);

    /** Idem, en excluant les affectations annulées par cascade (annulation du don). */
    Page<Affectation> findByStructureIdAndDecisionAndStatut(
            UUID structureId, DecisionAffectation decision, StatutAffectation statut, Pageable pageable);

    /** Affectations d'un don dans un statut donné (cascade d'annulation, §7.2). */
    List<Affectation> findByDonIdAndStatut(UUID donId, StatutAffectation statut);

    /** Verrou pessimiste sur la ligne d'affectation : sérialise les réceptions concurrentes (RM-08). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Affectation a where a.id = :id")
    Optional<Affectation> findByIdForUpdate(@Param("id") UUID id);

    /** Affectations regroupées dans une opération (RM-07). */
    List<Affectation> findByOperationId(UUID operationId);

    /** Affectations acceptées, non encore regroupées — pour le coordinateur (RM-07). */
    Page<Affectation> findByDecisionInAndOperationIdIsNull(
            Collection<DecisionAffectation> decisions, Pageable pageable);

    /** Affectations actives d'une structure destinataire (réceptions, RM-08). */
    Page<Affectation> findByStructureIdAndStatutNotIn(
            UUID structureId, Collection<StatutAffectation> statuts, Pageable pageable);
}
