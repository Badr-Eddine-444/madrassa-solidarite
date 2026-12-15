package ma.emsi.madrassa.utilisateurs.controller;

import jakarta.validation.Valid;
import ma.emsi.madrassa.utilisateurs.dto.AuthResponse;
import ma.emsi.madrassa.utilisateurs.dto.ConnexionRequest;
import ma.emsi.madrassa.utilisateurs.dto.InscriptionRequest;
import ma.emsi.madrassa.utilisateurs.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/inscription")
    public ResponseEntity<AuthResponse> inscription(@Valid @RequestBody InscriptionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.inscription(request));
    }

    @PostMapping("/connexion")
    public ResponseEntity<AuthResponse> connexion(@Valid @RequestBody ConnexionRequest request) {
        return ResponseEntity.ok(authService.connexion(request));
    }
}
