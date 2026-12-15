package ma.emsi.madrassa.utilisateurs.controller;

import jakarta.validation.Valid;
import ma.emsi.madrassa.utilisateurs.config.UserPrincipal;
import ma.emsi.madrassa.utilisateurs.dto.MotifRequest;
import ma.emsi.madrassa.utilisateurs.dto.StructureResponse;
import ma.emsi.madrassa.utilisateurs.dto.SuspendreStructureRequest;
import ma.emsi.madrassa.utilisateurs.dto.SuspendreUtilisateurRequest;
import ma.emsi.madrassa.utilisateurs.dto.UpdateRolesRequest;
import ma.emsi.madrassa.utilisateurs.dto.UtilisateurResponse;
import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/structures")
    public ResponseEntity<List<StructureResponse>> listStructures(
            @RequestParam(required = false) StatutStructure statut
    ) {
        return ResponseEntity.ok(adminService.listStructures(statut));
    }

    @GetMapping("/utilisateurs")
    public ResponseEntity<List<UtilisateurResponse>> listUtilisateurs() {
        return ResponseEntity.ok(adminService.listUtilisateurs());
    }

    @PutMapping("/structures/{id}/valider")
    public ResponseEntity<StructureResponse> validerStructure(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.validerStructure(id, principal.id()));
    }

    @PutMapping("/structures/{id}/refuser")
    public ResponseEntity<StructureResponse> refuserStructure(
            @PathVariable UUID id,
            @Valid @RequestBody MotifRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.refuserStructure(id, request, principal.id()));
    }

    @PutMapping("/structures/{id}/suspendre")
    public ResponseEntity<StructureResponse> suspendreStructure(
            @PathVariable UUID id,
            @RequestBody(required = false) SuspendreStructureRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.suspendreStructure(id, request, principal.id()));
    }

    @PutMapping("/utilisateurs/{id}/roles")
    public ResponseEntity<UtilisateurResponse> updateRoles(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateRolesRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.updateRoles(id, request, principal.id()));
    }

    @PutMapping("/utilisateurs/{id}/suspendre")
    public ResponseEntity<UtilisateurResponse> suspendreUtilisateur(
            @PathVariable UUID id,
            @RequestBody(required = false) SuspendreUtilisateurRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.suspendreUtilisateur(id, request, principal.id()));
    }
}
