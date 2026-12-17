package ma.emsi.madrassa.dons.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.dons.config.UtilisateurConnecte;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AnnulationRequest;
import ma.emsi.madrassa.dons.dto.CategorieMaterielResponse;
import ma.emsi.madrassa.dons.dto.DonCreationRequest;
import ma.emsi.madrassa.dons.dto.DonResponse;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.entity.StatutDon;
import ma.emsi.madrassa.dons.service.DonService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API des propositions de don (préfixe /api/v1, guide global §8). */
@RestController
@RequestMapping("/api/v1/dons")
public class DonController {

    private final DonService donService;

    public DonController(DonService donService) {
        this.donService = donService;
    }

    /** Proposer un don ciblé ou non ciblée. Rôle : DONATEUR. */
    @PostMapping
    public ResponseEntity<DonResponse> creer(
            @Valid @RequestBody DonCreationRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return ResponseEntity.status(HttpStatus.CREATED).body(donService.creer(request, utilisateur));
    }

    /** Suivre ses propositions. Rôle : DONATEUR. */
    @GetMapping("/mes-dons")
    public PageResponse<DonResponse> mesDons(
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(required = false) StatutDon statut,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return donService.mesDons(utilisateur, statut, page, taille);
    }

    /** Offres non ciblées à rapprocher. Rôle : COORDINATEUR. */
    @GetMapping("/non-cibles")
    public PageResponse<DonResponse> donsNonCibles(
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return donService.donsNonCibles(utilisateur, page, taille);
    }

    /** Signaler une annulation (motif obligatoire). Rôle : DONATEUR propriétaire. */
    @PostMapping("/{id}/annulation")
    public DonResponse annuler(
            @PathVariable UUID id,
            @Valid @RequestBody AnnulationRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return donService.annuler(id, request, utilisateur);
    }

    /**
     * Référentiel des catégories actives (alimente le select du formulaire de
     * don). Même préfixe {@code /api/v1/dons/**} routé par la Gateway.
     */
    @GetMapping("/categories")
    public List<CategorieMaterielResponse> categories() {
        return donService.categoriesActives();
    }
}
