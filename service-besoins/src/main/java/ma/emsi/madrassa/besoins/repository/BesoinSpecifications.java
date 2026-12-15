package ma.emsi.madrassa.besoins.repository;

import ma.emsi.madrassa.besoins.entity.Besoin;
import ma.emsi.madrassa.besoins.entity.PrioriteBesoin;
import ma.emsi.madrassa.besoins.entity.StatutBesoin;
import org.springframework.data.jpa.domain.Specification;

public final class BesoinSpecifications {

    private BesoinSpecifications() {
    }

    public static Specification<Besoin> hasStatut(StatutBesoin statut) {
        return (root, query, cb) -> cb.equal(root.get("statut"), statut);
    }

    public static Specification<Besoin> hasCategorieId(Integer categorieId) {
        return (root, query, cb) -> categorieId == null
                ? null
                : cb.equal(root.get("categorie").get("id"), categorieId);
    }

    public static Specification<Besoin> hasRegion(String region) {
        return (root, query, cb) -> (region == null || region.isBlank())
                ? null
                : cb.equal(cb.lower(root.get("region")), region.trim().toLowerCase());
    }

    public static Specification<Besoin> hasVille(String ville) {
        return (root, query, cb) -> (ville == null || ville.isBlank())
                ? null
                : cb.equal(cb.lower(root.get("ville")), ville.trim().toLowerCase());
    }

    public static Specification<Besoin> hasPriorite(PrioriteBesoin priorite) {
        return (root, query, cb) -> priorite == null
                ? null
                : cb.equal(root.get("priorite"), priorite);
    }
}
