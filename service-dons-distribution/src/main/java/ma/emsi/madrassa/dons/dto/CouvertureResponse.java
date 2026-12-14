package ma.emsi.madrassa.dons.dto;

import java.util.UUID;

/**
 * Couverture d'un besoin vue par service-besoins (guide global §9, option a) :
 * quantités acceptées détenues par ce service. La quantité reçue provient des
 * confirmations de réception (Sprint 3) — 0 tant qu'aucune réception n'existe.
 */
public record CouvertureResponse(
        UUID besoinId, long quantiteAccepteeTotale, long quantiteRecueTotale) {}
