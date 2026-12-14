package ma.emsi.madrassa.audit.entity;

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
 * Événement d'audit, append-only (RM-09, RM-12) : aucune modification ni
 * suppression n'est possible, une correction = un nouvel événement.
 */
@Entity
@Table(name = "evenement_audit")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvenementAudit {

    @Id
    private UUID id;

    @Column(name = "source_service", nullable = false, length = 60)
    private String sourceService;

    /** NULL pour un événement système (RM-12). */
    @Column(name = "acteur_id")
    private UUID acteurId;

    @Column(nullable = false, length = 80)
    private String action;

    @Column(name = "cible_type", nullable = false, length = 60)
    private String cibleType;

    @Column(name = "cible_id", nullable = false, length = 100)
    private String cibleId;

    /** JSON libre, jamais de mot de passe ni de secret (§9 du guide global). */
    @Column
    private String details;

    @Column(nullable = false)
    private Instant horodatage;
}
