package ma.emsi.madrassa.dons.exception;

/** Service dépendant indisponible (HTTP 503), ex. vérification du besoin ciblé impossible. */
public class ServiceIndisponibleException extends RuntimeException {

    public ServiceIndisponibleException(String message) {
        super(message);
    }
}
