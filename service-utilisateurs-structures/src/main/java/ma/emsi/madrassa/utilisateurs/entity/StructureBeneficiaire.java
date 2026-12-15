package ma.emsi.madrassa.utilisateurs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "structure_beneficiaire")
@Getter
@Setter
@NoArgsConstructor
public class StructureBeneficiaire {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "nom", nullable = false, length = 150)
    private String nom;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private TypeStructure type;

    @Column(name = "region", nullable = false, length = 100)
    private String region;

    @Column(name = "ville", nullable = false, length = 100)
    private String ville;

    @Column(name = "contact", nullable = false, length = 150)
    private String contact;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 30)
    private StatutStructure statut = StatutStructure.EN_ATTENTE;

    @Column(name = "motif", columnDefinition = "TEXT")
    private String motif;

    @Column(name = "date_validation")
    private LocalDateTime dateValidation;
}
