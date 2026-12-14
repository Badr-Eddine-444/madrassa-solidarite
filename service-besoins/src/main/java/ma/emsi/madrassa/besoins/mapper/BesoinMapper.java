package ma.emsi.madrassa.besoins.mapper;

import ma.emsi.madrassa.besoins.dto.BesoinResponse;
import ma.emsi.madrassa.besoins.dto.CategorieMaterielResponse;
import ma.emsi.madrassa.besoins.dto.InternalBesoinResponse;
import ma.emsi.madrassa.besoins.entity.Besoin;
import ma.emsi.madrassa.besoins.entity.CategorieMateriel;
import ma.emsi.madrassa.besoins.entity.EtatCouverture;
import org.springframework.stereotype.Component;

@Component
public class BesoinMapper {

    public CategorieMaterielResponse toCategorieResponse(CategorieMateriel categorie) {
        return new CategorieMaterielResponse(
                categorie.getId(),
                categorie.getLibelle(),
                categorie.getUniteParDefaut()
        );
    }

    public BesoinResponse toResponse(Besoin besoin, int quantiteCouverte) {
        int safeCouverte = Math.max(0, quantiteCouverte);
        EtatCouverture etat = computeEtatCouverture(safeCouverte, besoin.getQuantiteDemandee());
        return new BesoinResponse(
                besoin.getId(),
                besoin.getStructureId(),
                besoin.getCategorie().getId(),
                besoin.getCategorie().getLibelle(),
                besoin.getTitre(),
                besoin.getDescription(),
                besoin.getQuantiteDemandee(),
                besoin.getUnite(),
                besoin.getPriorite(),
                besoin.getRegion(),
                besoin.getVille(),
                besoin.getEcheance(),
                besoin.getStatut(),
                besoin.getVersion(),
                besoin.getDateCreation(),
                safeCouverte,
                etat
        );
    }

    public InternalBesoinResponse toInternalResponse(Besoin besoin) {
        return new InternalBesoinResponse(
                besoin.getId(),
                besoin.getStructureId(),
                besoin.getCategorie().getId(),
                besoin.getCategorie().getLibelle(),
                besoin.getTitre(),
                besoin.getQuantiteDemandee(),
                besoin.getUnite(),
                besoin.getStatut()
        );
    }

    private EtatCouverture computeEtatCouverture(int quantiteCouverte, int quantiteDemandee) {
        if (quantiteCouverte <= 0) {
            return EtatCouverture.NON_COUVERT;
        }
        if (quantiteCouverte >= quantiteDemandee) {
            return EtatCouverture.COUVERT;
        }
        return EtatCouverture.PARTIELLEMENT_COUVERT;
    }
}
