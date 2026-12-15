package ma.emsi.madrassa.dons.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ligne de contrôle par besoin (RM-06, référentiel §6.5) : sans données
 * métier, sert uniquement de cible de verrouillage pessimiste pour sérialiser
 * les créations d'affectations concurrentes sur un même besoin.
 */
@Entity
@Table(name = "verrou_besoin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerrouBesoin {

    @Id
    @Column(name = "besoin_id")
    private UUID besoinId;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;
}
