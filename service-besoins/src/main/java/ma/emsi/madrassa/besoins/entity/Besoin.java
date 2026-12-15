package ma.emsi.madrassa.besoins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "besoin")
@Getter
@Setter
@NoArgsConstructor
public class Besoin {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "categorie_id", nullable = false)
    private CategorieMateriel categorie;

    @Column(name = "titre", nullable = false, length = 150)
    private String titre;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "quantite_demandee", nullable = false)
    private Integer quantiteDemandee;

    @Column(name = "unite", nullable = false, length = 50)
    private String unite;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", nullable = false, length = 20)
    private PrioriteBesoin priorite;

    @Column(name = "region", nullable = false, length = 100)
    private String region;

    @Column(name = "ville", nullable = false, length = 100)
    private String ville;

    @Column(name = "echeance")
    private LocalDate echeance;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 30)
    private StatutBesoin statut = StatutBesoin.BROUILLON;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation = LocalDateTime.now();
}
