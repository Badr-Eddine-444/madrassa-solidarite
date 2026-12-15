package ma.emsi.madrassa.dons.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Confirmation de réception (RM-08) : ligne append-only, jamais modifiée ni
 * supprimée. Le cumul des quantités est contrôlé par le service.
 */
@Entity
@Table(name = "confirmation_reception")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmationReception {

    @Id
    private UUID id;

    @Column(name = "affectation_id", nullable = false)
    private UUID affectationId;

    @Column(name = "quantite_recue", nullable = false)
    private int quantiteRecue;

    @Column(name = "date_reception", nullable = false)
    private LocalDate dateReception;

    @Column(nullable = false)
    private boolean conforme;

    @Column(name = "commentaire_ecart")
    private String commentaireEcart;

    @Column(name = "confirme_par", nullable = false)
    private UUID confirmePar;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;
}
