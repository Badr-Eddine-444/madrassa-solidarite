package ma.emsi.madrassa.utilisateurs.controller;

import jakarta.validation.Valid;
import ma.emsi.madrassa.utilisateurs.config.UserPrincipal;
import ma.emsi.madrassa.utilisateurs.dto.UpdateProfilRequest;
import ma.emsi.madrassa.utilisateurs.dto.UtilisateurResponse;
import ma.emsi.madrassa.utilisateurs.service.UtilisateurService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/utilisateurs")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;

    public UtilisateurController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @GetMapping("/moi")
    public ResponseEntity<UtilisateurResponse> getMoi(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(utilisateurService.getProfil(principal.id()));
    }

    @PutMapping("/moi")
    public ResponseEntity<UtilisateurResponse> updateMoi(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfilRequest request
    ) {
        return ResponseEntity.ok(utilisateurService.updateProfil(principal.id(), request));
    }
}
