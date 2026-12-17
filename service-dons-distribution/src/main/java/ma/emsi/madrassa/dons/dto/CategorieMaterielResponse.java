package ma.emsi.madrassa.dons.dto;

/** Vue du référentiel de catégories (RM-11) consommée par le formulaire de don. */
public record CategorieMaterielResponse(String code, String libelle, String uniteReference) {

    public static CategorieMaterielResponse of(
            ma.emsi.madrassa.dons.entity.CategorieMateriel categorie) {
        return new CategorieMaterielResponse(
                categorie.getCode(), categorie.getLibelle(), categorie.getUniteReference());
    }
}
