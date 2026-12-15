package ma.emsi.madrassa.dons.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import ma.emsi.madrassa.dons.config.UtilisateurConnecte;
import ma.emsi.madrassa.dons.config.UtilisateurCourant;
import ma.emsi.madrassa.dons.dto.AjoutAffectationsRequest;
import ma.emsi.madrassa.dons.dto.OperationCreationRequest;
import ma.emsi.madrassa.dons.dto.OperationResponse;
import ma.emsi.madrassa.dons.dto.OperationStatutRequest;
import ma.emsi.madrassa.dons.dto.PageResponse;
import ma.emsi.madrassa.dons.dto.ReceptionRequest;
import ma.emsi.madrassa.dons.dto.ReceptionResponse;
import ma.emsi.madrassa.dons.entity.StatutOperation;
import ma.emsi.madrassa.dons.service.OperationService;
import ma.emsi.madrassa.dons.service.ReceptionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API des opérations de distribution et des confirmations de réception (RM-07, RM-08). */
@RestController
@RequestMapping("/api/v1")
public class OperationReceptionController {

    private final OperationService operationService;
    private final ReceptionService receptionService;

    public OperationReceptionController(OperationService operationService, ReceptionService receptionService) {
        this.operationService = operationService;
        this.receptionService = receptionService;
    }

    /** Créer une opération. Rôle : COORDINATEUR. */
    @PostMapping("/operations")
    public ResponseEntity<OperationResponse> creerOperation(
            @Valid @RequestBody OperationCreationRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(operationService.creer(request, utilisateur));
    }

    /** Détail d'une opération avec ses affectations regroupées. */
    @GetMapping("/operations/{id}")
    public OperationResponse getOperation(
            @PathVariable UUID id, @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return operationService.getParId(id, utilisateur);
    }

    /** Liste paginée des opérations (filtre statut optionnel). */
    @GetMapping("/operations")
    public PageResponse<OperationResponse> listerOperations(
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(required = false) StatutOperation statut,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return operationService.lister(statut, utilisateur, page, taille);
    }

    /** Regrouper des affectations acceptées dans l'opération. Rôle : COORDINATEUR. */
    @PostMapping("/operations/{id}/affectations")
    public OperationResponse ajouterAffectations(
            @PathVariable UUID id,
            @Valid @RequestBody AjoutAffectationsRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return operationService.ajouterAffectations(id, request, utilisateur);
    }

    /** Faire avancer le statut (PLANIFIEE → EN_COURS → CLOTUREE). Rôle : COORDINATEUR. */
    @PutMapping("/operations/{id}/statut")
    public OperationResponse changerStatut(
            @PathVariable UUID id,
            @Valid @RequestBody OperationStatutRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return operationService.changerStatut(id, request, utilisateur);
    }

    /**
     * Confirmer une réception. Rôle : REPRESENTANT de la structure destinataire
     * uniquement — le coordinateur ne peut pas confirmer à sa place (§3.5).
     */
    @PostMapping("/affectations/{id}/receptions")
    public ResponseEntity<ReceptionResponse> confirmerReception(
            @PathVariable UUID id,
            @Valid @RequestBody ReceptionRequest request,
            @UtilisateurConnecte UtilisateurCourant utilisateur) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receptionService.confirmer(id, request, utilisateur));
    }

    /** Historique paginé des réceptions d'une affectation (append-only). */
    @GetMapping("/affectations/{id}/receptions")
    public PageResponse<ReceptionResponse> historiqueReceptions(
            @PathVariable UUID id,
            @UtilisateurConnecte UtilisateurCourant utilisateur,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return receptionService.historique(id, utilisateur, page, taille);
    }
}
