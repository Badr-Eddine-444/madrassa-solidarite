package ma.emsi.madrassa.utilisateurs.controller;

import jakarta.validation.Valid;
import ma.emsi.madrassa.utilisateurs.config.UserPrincipal;
import ma.emsi.madrassa.utilisateurs.dto.CreateStructureRequest;
import ma.emsi.madrassa.utilisateurs.dto.StructureResponse;
import ma.emsi.madrassa.utilisateurs.service.StructureService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/structures")
public class StructureController {

    private final StructureService structureService;

    public StructureController(StructureService structureService) {
        this.structureService = structureService;
    }

    @PostMapping
    public ResponseEntity<StructureResponse> creerStructure(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateStructureRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(structureService.creerStructure(principal.id(), request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StructureResponse> getStructure(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(structureService.getStructure(id, principal));
    }
}
