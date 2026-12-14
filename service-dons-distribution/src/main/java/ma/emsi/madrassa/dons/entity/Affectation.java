package ma.emsi.madrassa.dons.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Affectation : entité pivot entre Don et Besoin (RM-05).
 * La décision d'acceptation/refus de la structure destinataire vit ici (RM-04).
 */
@Entity
@Table(name = "affectation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Affectation {

    @Id
    private UUID id;

    @Column(name = "don_id", nullable = false)
    private UUID donId;

    /** Référence logique vers db_besoins.besoin (UUID, pas de FK SQL). */
    @Column(name = "besoin_id", nullable = false)
    private UUID besoinId;

    /** Structure destinataire, copiée depuis le besoin à la création. */
    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    /** Rempli au Sprint 3 (regroupement dans une opération). */
    @Column(name = "operation_id")
    private UUID operationId;

    @Column(name = "quantite_affectee", nullable = false)
    private int quantiteAffectee;

    /** Renseignée à la décision (RM-04) ; NULL tant qu'elle est en attente. */
    @Column(name = "quantite_acceptee")
    private Integer quantiteAcceptee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DecisionAffectation decision;

    @Column(name = "motif_decision", length = 500)
    private String motifDecision;

    @Column(name = "date_decision")
    private Instant dateDecision;

    @Column(name = "decide_par")
    private UUID decidePar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutAffectation statut;

    @Version
    private long version;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification;
}
