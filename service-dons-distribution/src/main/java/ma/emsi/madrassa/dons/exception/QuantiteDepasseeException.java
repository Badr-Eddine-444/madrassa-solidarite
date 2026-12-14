package ma.emsi.madrassa.dons.exception;

/** Dépassement de quantité (HTTP 409 QUANTITE_DEPASSE, guide global §8). */
public class QuantiteDepasseeException extends ConflitMetierException {

    public QuantiteDepasseeException(String message) {
        super(message);
    }
}
