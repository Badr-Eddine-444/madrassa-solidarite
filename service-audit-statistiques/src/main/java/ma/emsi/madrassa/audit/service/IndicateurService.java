package ma.emsi.madrassa.audit.service;

import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import ma.emsi.madrassa.audit.dto.IndicateurResponse;
import ma.emsi.madrassa.audit.entity.EvenementAudit;
import ma.emsi.madrassa.audit.repository.EvenementAuditRepository;
import ma.emsi.madrassa.audit.repository.IndicateurAgregatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Indicateurs publics agrégés (F9, référentiel §7.3) : statistiques
 * dépersonnalisées calculées à partir des événements d'audit.
 *
 * <p>Recalcul (appelé par le service émetteur après chaque mutation métier
 * quantitative : réception confirmée) : reconstruit pour chaque clé
 * <ul>
 *   <li>le total général (ventilation NULL) ;</li>
 *   <li>la ventilation par categorie_code (extrait des détails d'audit).</li>
 * </ul>
 * La ventilation par structure et par région est prévue par le schéma mais
 * non alimentée dans ce sprint (la structure du bénéficiaire n'est pas dans
 * les détails d'audit actuels) — limitation documentée au rapport Sprint 5.
 *
 * <p>Aucune donnée personnelle : seules des quantités et des codes de catégorie.
 */
@Service
public class IndicateurService {

    private static final Logger LOG = LoggerFactory.getLogger(IndicateurService.class);

    static final String CLE_DONS_DISTRIBUES = "DONS_DISTRIBUES";
    static final String CLE_QUANTITES_RECUES = "QUANTITES_RECUES";
    static final String CLE_DONS_PROPOSES = "DONS_PROPOSES";

    /** Actions d'audit sources des indicateurs (référentiel §7.2). */
    private static final String ACTION_RECEPTION = "RECEPTION_CONFIRMEE";
    private static final String ACTION_DON_PROPOSE = "DON_PROPOSE";

    private final EvenementAuditRepository evenementRepository;
    private final IndicateurAgregatRepository indicateurRepository;

    public IndicateurService(
            EvenementAuditRepository evenementRepository,
            IndicateurAgregatRepository indicateurRepository) {
        this.evenementRepository = evenementRepository;
        this.indicateurRepository = indicateurRepository;
    }

    /**
     * Recalcule et upsert les indicateurs à partir du journal d'audit.
     * Retourne le nombre de lignes écrites (insérées ou mises à jour).
     */
    @Transactional
    public int recalculer() {
        List<EvenementAudit> evenements = evenementRepository.findByActionOrderByHorodatageAsc(ACTION_RECEPTION);

        long totalRecus = 0;
        TreeMap<String, Long> parCategorie = new TreeMap<>();
        for (EvenementAudit e : evenements) {
            long quantite = extraireQuantiteRecue(e.getDetails());
            if (quantite <= 0) {
                continue;
            }
            totalRecus += quantite;
            String categorie = extraireValeurDetail(e.getDetails(), "categorie");
            if (categorie != null && !categorie.isBlank()) {
                parCategorie.merge(categorie, quantite, Long::sum);
            }
        }

        int lignes = 0;
        lignes += upsert(CLE_QUANTITES_RECUES, null, totalRecus);
        lignes += upsert(CLE_DONS_DISTRIBUES, null, totalRecus);
        for (var entree : parCategorie.entrySet()) {
            lignes += upsert(CLE_QUANTITES_RECUES, entree.getKey(), entree.getValue());
            lignes += upsert(CLE_DONS_DISTRIBUES, entree.getKey(), entree.getValue());
        }

        // DONS_PROPOSES : nombre de propositions de dons (journal DON_PROPOSE),
        // total + ventilation par catégorie (détails « categorie=CODE »).
        List<EvenementAudit> propositions =
                evenementRepository.findByActionOrderByHorodatageAsc(ACTION_DON_PROPOSE);
        TreeMap<String, Long> parCategorieProposee = new TreeMap<>();
        for (EvenementAudit e : propositions) {
            String categorie = extraireValeurDetail(e.getDetails(), "categorie");
            if (categorie != null && !categorie.isBlank()) {
                parCategorieProposee.merge(categorie, 1L, Long::sum);
            }
        }
        lignes += upsert(CLE_DONS_PROPOSES, null, propositions.size());
        for (var entree : parCategorieProposee.entrySet()) {
            lignes += upsert(CLE_DONS_PROPOSES, entree.getKey(), entree.getValue());
        }

        LOG.debug("Indicateurs F9 recalcules : {} ligne(s), totalRecus={}", lignes, totalRecus);
        return lignes;
    }

    private int upsert(String cle, String categorieCode, long valeur) {
        indicateurRepository.upsert(UUID.randomUUID(), cle, categorieCode, null, null, valeur);
        return 1;
    }

    /** Lecture publique (sans authentification) des indicateurs d'une clé. */
    @Transactional(readOnly = true)
    public List<IndicateurResponse> consulter(String cle) {
        if (cle == null || cle.isBlank()) {
            return indicateurRepository.findAll().stream().map(IndicateurResponse::of).toList();
        }
        return indicateurRepository.findByCle(cle).stream().map(IndicateurResponse::of).toList();
    }

    /**
     * Extrait la quantité reçue des détails d'audit :
     * {@code quantiteRecue=12,cumul=...} (format publié par ReceptionService).
     * Retourne 0 si absente ou non numérique.
     */
    static long extraireQuantiteRecue(String details) {
        String valeur = extraireValeurDetail(details, "quantiteRecue");
        if (valeur == null) {
            valeur = extraireValeurDetail(details, "quantite");
        }
        if (valeur == null) {
            return 0;
        }
        try {
            return Long.parseLong(valeur.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static String extraireValeurDetail(String details, String cle) {
        if (details == null) {
            return null;
        }
        for (String partie : details.split(",")) {
            String[] kv = partie.split("=", 2);
            if (kv.length == 2 && kv[0].trim().equals(cle)) {
                return kv[1].trim();
            }
        }
        return null;
    }
}
