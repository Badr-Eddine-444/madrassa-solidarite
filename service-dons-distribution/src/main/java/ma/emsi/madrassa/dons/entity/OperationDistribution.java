package ma.emsi.madrassa.dons.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Opération de distribution (RM-07) : regroupe des affectations de structures
 * éventuellement différentes. Aucun lien direct vers une structure.
 */
@Entity
@Table(name = "operation_distribution")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OperationDistribution {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    @Column(name = "coordinateur_id", nullable = false)
    private UUID coordinateurId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutOperation statut;

    @Column(name = "date_prevue")
    private LocalDate datePrevue;

    @Column(name = "date_cloture")
    private Instant dateCloture;

    @Column
    private String notes;

    @Version
    private long version;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification;
}
