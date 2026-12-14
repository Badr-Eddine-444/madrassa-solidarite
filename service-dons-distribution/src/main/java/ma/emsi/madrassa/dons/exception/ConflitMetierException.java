package ma.emsi.madrassa.dons.exception;

/** Règle métier violée ou conflit d'état (HTTP 409), ex. double annulation. */
public class ConflitMetierException extends RuntimeException {

    public ConflitMetierException(String message) {
        super(message);
    }
}
