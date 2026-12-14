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

@Entity
@Table(name = "don")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Don {

    @Id
    private UUID id;

    @Column(name = "donateur_id", nullable = false)
    private UUID donateurId;

    /** Référence logique inter-services (UUID), aucune clé étrangère SQL. */
    @Column(name = "besoin_cible_id")
    private UUID besoinCibleId;

    @Column(name = "categorie_code", nullable = false, length = 50)
    private String categorieCode;

    @Column(name = "quantite_proposee", nullable = false)
    private int quantiteProposee;

    @Column(name = "quantite_acceptee", nullable = false)
    private int quantiteAcceptee;

    @Column(name = "quantite_affectee", nullable = false)
    private int quantiteAffectee;

    @Column(name = "quantite_recue", nullable = false)
    private int quantiteRecue;

    @Column(nullable = false, length = 30)
    private String unite;

    @Column(name = "etat_descriptif", length = 500)
    private String etatDescriptif;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutDon statut;

    @Column(name = "motif_annulation", length = 500)
    private String motifAnnulation;

    @Version
    private long version;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    @Column(name = "date_annulation")
    private Instant dateAnnulation;

    /** Solde disponible = proposé − affecté (RM-06). */
    public int soldeDisponible() {
        return quantiteProposee - quantiteAffectee;
    }
}
