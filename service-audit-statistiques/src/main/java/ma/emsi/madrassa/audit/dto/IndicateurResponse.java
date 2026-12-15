package ma.emsi.madrassa.audit.dto;

import java.time.Instant;
import java.util.UUID;
import ma.emsi.madrassa.audit.entity.IndicateurAgregat;

/** Vue publique d'un indicateur agrégé (F9) : aucune donnée personnelle. */
public record IndicateurResponse(
        UUID id,
        String cle,
        String categorieCode,
        String region,
        UUID structureId,
        long valeur,
        Instant dateModification) {

    public static IndicateurResponse of(IndicateurAgregat indicateur) {
        return new IndicateurResponse(
                indicateur.getId(),
                indicateur.getCle(),
                indicateur.getCategorieCode(),
                indicateur.getRegion(),
                indicateur.getStructureId(),
                indicateur.getValeur(),
                indicateur.getDateModification());
    }
}
