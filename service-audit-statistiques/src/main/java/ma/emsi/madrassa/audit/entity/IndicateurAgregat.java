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
 * Indicateur agrégé public (F9, référentiel §7.3) : statistique dépersonnalisée
 * alimentant les vues publiques. Aucune donnée personnelle, aucun identifiant
 * de donateur/représentant.
 *
 * <p>Ventilations toutes optionnelles : categorieCode, region, structureId.
 * L'unicité est sur (cle, categorieCode, region, structureId) avec
 * NULLS NOT DISTINCT (voir migration V3).
 */
@Entity
@Table(name = "indicateur_agregat")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IndicateurAgregat {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "cle", nullable = false, length = 80)
    private String cle;

    @Column(name = "categorie_code", length = 40)
    private String categorieCode;

    @Column(name = "region", length = 100)
    private String region;

    @Column(name = "structure_id")
    private UUID structureId;

    @Column(name = "valeur", nullable = false)
    private long valeur;

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification;
}
