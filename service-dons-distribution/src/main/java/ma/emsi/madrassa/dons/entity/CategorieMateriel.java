package ma.emsi.madrassa.dons.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Référentiel normalisé des catégories et unités (RM-11). */
@Entity
@Table(name = "categorie_materiel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CategorieMateriel {

    @Id
    @Column(length = 50)
    private String code;

    @Column(nullable = false, length = 120)
    private String libelle;

    @Column(name = "unite_reference", nullable = false, length = 30)
    private String uniteReference;

    @Column(nullable = false)
    private boolean actif;
}
