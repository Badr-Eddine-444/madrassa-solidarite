package ma.emsi.madrassa.dons.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ma.emsi.madrassa.dons.config.UtilisateurConnecte;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AffectationCreationRequest;
import ma.emsi.madrassa.dons.dto.AffectationResponse;
import ma.emsi.madrassa.dons.dto.CouvertureResponse;
import ma.emsi.madrassa.dons.dto.DecisionRequest;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.service.AffectationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API des affectations (préfixe /api/v1, guide global §8) + endpoint interne de couverture. */
@RestController
public class AffectationController {

    private final AffectationService affectationService;

    public AffectationController(AffectationService affectationService) {
        this.affectationService = affectationService;
    }

    /** Créer une affectation (don + besoin + quantité). Rôle : COORDINATEUR. */
    @PostMapping("/api/v1/affectations")
    public ResponseEntity<AffectationResponse> creer(
            @Valid @RequestBody AffectationCreationRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(affectationService.creer(request, utilisateur));
    }

    /** Affectations à décider pour la structure du représentant. Rôle : REPRESENTANT. */
    @GetMapping("/api/v1/affectations/a-decider")
    public PageResponse<AffectationResponse> aDecider(
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return affectationService.aDecider(utilisateur, page, taille);
    }

    /** Affectations acceptées non regroupées. Rôle : COORDINATEUR (RM-07). */
    @GetMapping("/api/v1/affectations/disponibles")
    public PageResponse<AffectationResponse> disponibles(
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return affectationService.disponibles(utilisateur, page, taille);
    }

    /** Affectations actives de la structure du représentant (réceptions RM-08). Rôle : REPRESENTANT. */
    @GetMapping("/api/v1/affectations/mes-affectations")
    public PageResponse<AffectationResponse> mesAffectations(
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return affectationService.mesAffectations(utilisateur, page, taille);
    }

    /** Décision du représentant destinataire (totale/partielle/refus). Rôle : REPRESENTANT concerné. */
    @PostMapping("/api/v1/affectations/{id}/decision")
    public AffectationResponse decider(
            @PathVariable UUID id,
            @Valid @RequestBody DecisionRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return affectationService.decider(id, request, utilisateur);
    }

    /**
     * Endpoint interne (non exposé par la Gateway) : quantités acceptées par
     * besoin pour le calcul de couverture côté service-besoins (guide global §9).
     */
    @GetMapping("/internal/v1/couvertures")
    public List<CouvertureResponse> couvertures(@RequestParam("besoinIds") List<UUID> besoinIds) {
        return affectationService.couvertures(besoinIds);
    }

    /**
     * Contrat réel attendu par Badr ({@code DonsClientService}) :
     * {@code GET /internal/couvertures?besoinIds=id1,id2} → carte
     * {@code {besoinId → quantité couverte}}, où la couverture = quantité
     * acceptée (décisions ACCEPTÉE/PARTIELLEMENT_ACCEPTÉE). Conservé en
     * parallèle de l'endpoint riche ci-dessus, inchangé.
     */
    @GetMapping("/internal/couvertures")
    public Map<UUID, Integer> couverturesBadr(@RequestParam("besoinIds") List<UUID> besoinIds) {
        return affectationService.couverturesCarte(besoinIds);
    }
}
