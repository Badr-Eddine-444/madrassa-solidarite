package ma.emsi.madrassa.audit.repository;

import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.audit.entity.IndicateurAgregat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IndicateurAgregatRepository extends JpaRepository<IndicateurAgregat, UUID> {

    /**
     * Upsert atomique : insère la valeur si la ventilation n'existe pas,
     * sinon la remplace. La contrainte UNIQUE NULLS NOT DISTINCT (V3) rend
     * l'inférence de conflit fiable même avec des ventilations NULL.
     */
    @Modifying
    @Query(
            nativeQuery = true,
            value =
                    """
                    insert into indicateur_agregat
                        (id, cle, categorie_code, region, structure_id, valeur, date_modification)
                    values (:id, :cle, :categorieCode, :region, :structureId, :valeur, now())
                    on conflict (cle, categorie_code, region, structure_id)
                    do update set valeur = excluded.valeur, date_modification = now()
                    """)
    void upsert(
            @Param("id") UUID id,
            @Param("cle") String cle,
            @Param("categorieCode") String categorieCode,
            @Param("region") String region,
            @Param("structureId") UUID structureId,
            @Param("valeur") long valeur);

    /** Toutes les ventilations d'une clé (vue publique F9). */
    List<IndicateurAgregat> findByCle(String cle);

    /** Totaux et ventilations par catégorie pour le recalcul (somme des quantités reçues). */
    @Query(
            """
            select c from IndicateurAgregat c
            where c.cle = :cle and c.structureId is null and c.region is null
            """)
    List<IndicateurAgregat> findParCategorie(
            @Param("cle") String cle);
}
