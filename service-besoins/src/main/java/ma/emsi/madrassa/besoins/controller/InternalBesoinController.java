package ma.emsi.madrassa.besoins.controller;

import ma.emsi.madrassa.besoins.dto.InternalBesoinResponse;
import ma.emsi.madrassa.besoins.service.BesoinService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/besoins")
public class InternalBesoinController {

    private final BesoinService besoinService;

    public InternalBesoinController(BesoinService besoinService) {
        this.besoinService = besoinService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<InternalBesoinResponse> getBesoin(@PathVariable UUID id) {
        return ResponseEntity.ok(besoinService.getInternalBesoin(id));
    }
}
