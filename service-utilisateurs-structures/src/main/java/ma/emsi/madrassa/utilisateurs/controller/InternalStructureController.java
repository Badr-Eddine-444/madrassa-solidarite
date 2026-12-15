package ma.emsi.madrassa.utilisateurs.controller;

import ma.emsi.madrassa.utilisateurs.dto.InternalStructureResponse;
import ma.emsi.madrassa.utilisateurs.service.StructureService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/structures")
public class InternalStructureController {

    private final StructureService structureService;

    public InternalStructureController(StructureService structureService) {
        this.structureService = structureService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<InternalStructureResponse> getStructure(@PathVariable UUID id) {
        return ResponseEntity.ok(structureService.getInternalStructure(id));
    }
}
