package ma.emsi.madrassa.besoins.controller;

import jakarta.validation.Valid;
import ma.emsi.madrassa.besoins.config.UserPrincipal;
import ma.emsi.madrassa.besoins.dto.BesoinResponse;
import ma.emsi.madrassa.besoins.dto.CreateBesoinRequest;
import ma.emsi.madrassa.besoins.dto.UpdateBesoinRequest;
import ma.emsi.madrassa.besoins.entity.PrioriteBesoin;
import ma.emsi.madrassa.besoins.service.BesoinService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/besoins")
public class BesoinController {

    private final BesoinService besoinService;

    public BesoinController(BesoinService besoinService) {
        this.besoinService = besoinService;
    }

    @GetMapping
    public ResponseEntity<Page<BesoinResponse>> listBesoins(
            @RequestParam(required = false) Integer categorieId,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) PrioriteBesoin priorite,
            @PageableDefault(size = 20, sort = "dateCreation", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(besoinService.listBesoinsPublies(categorieId, region, ville, priorite, pageable));
    }

    @GetMapping("/mes-besoins")
    public ResponseEntity<List<BesoinResponse>> listMesBesoins(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(besoinService.listMesBesoins(principal));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BesoinResponse> getBesoin(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(besoinService.getBesoinById(id, principal));
    }

    @PostMapping
    public ResponseEntity<BesoinResponse> creerBesoin(
            @Valid @RequestBody CreateBesoinRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(besoinService.creerBesoin(request, principal));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BesoinResponse> modifierBesoin(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateBesoinRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(besoinService.modifierBesoin(id, request, principal));
    }

    @PostMapping("/{id}/publier")
    public ResponseEntity<BesoinResponse> publierBesoin(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(besoinService.publierBesoin(id, principal));
    }

    @PostMapping("/{id}/cloturer")
    public ResponseEntity<BesoinResponse> cloturerBesoin(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(besoinService.cloturerBesoin(id, principal));
    }

    @PostMapping("/{id}/annuler")
    public ResponseEntity<BesoinResponse> annulerBesoin(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(besoinService.annulerBesoin(id, principal));
    }
}
