package ma.emsi.madrassa.dons.exception;

/** Accès refusé : rôle requis absent ou ressource d'un tiers (HTTP 403). */
public class AccesRefuseException extends RuntimeException {

    public AccesRefuseException(String message) {
        super(message);
    }
}
