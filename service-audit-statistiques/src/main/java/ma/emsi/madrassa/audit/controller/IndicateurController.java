package ma.emsi.madrassa.audit.controller;

import java.util.List;
import ma.emsi.madrassa.audit.dto.IndicateurResponse;
import ma.emsi.madrassa.audit.service.IndicateurService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Indicateurs publics (F9, référentiel §7.3) :
 * <ul>
 *   <li>lecture publique {@code GET /api/v1/indicateurs} (aucune donnée
 *       personnelle, pas de contrôle de rôle) ;</li>
 *   <li>recalcul interne {@code POST /internal/v1/indicateurs/recalculer},
 *       déclenché par le service dons-distribution après chaque réception
 *       confirmée (non exposé par la Gateway).</li>
 * </ul>
 */
@RestController
public class IndicateurController {

    private final IndicateurService indicateurService;

    public IndicateurController(IndicateurService indicateurService) {
        this.indicateurService = indicateurService;
    }

    /** Lecture publique : toutes les clés, ou une seule via ?cle=. */
    @GetMapping("/api/v1/audit/indicateurs")
    public List<IndicateurResponse> consulter(
            @RequestParam(required = false) String cle) {
        return indicateurService.consulter(cle);
    }

    /** Recalcul interne : reconstruit les indicateurs depuis le journal d'audit. */
    @PostMapping("/internal/audit/indicateurs/recalculer")
    public RecalculResponse recalculer() {
        int lignes = indicateurService.recalculer();
        return new RecalculResponse(lignes);
    }

    public record RecalculResponse(int lignesRecalculees) {}
}
