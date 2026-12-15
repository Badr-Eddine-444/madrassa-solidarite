package ma.emsi.madrassa.besoins.controller;

import ma.emsi.madrassa.besoins.dto.CategorieMaterielResponse;
import ma.emsi.madrassa.besoins.service.BesoinService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
public class CategorieController {

    private final BesoinService besoinService;

    public CategorieController(BesoinService besoinService) {
        this.besoinService = besoinService;
    }

    @GetMapping
    public ResponseEntity<List<CategorieMaterielResponse>> listCategories() {
        return ResponseEntity.ok(besoinService.listCategories());
    }
}
