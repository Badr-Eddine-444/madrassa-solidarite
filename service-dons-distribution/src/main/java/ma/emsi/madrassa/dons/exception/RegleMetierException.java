package ma.emsi.madrassa.dons.exception;

/** Règle métier violée non liée à un dépassement (HTTP 422, guide global §8). */
public class RegleMetierException extends RuntimeException {

    public RegleMetierException(String message) {
        super(message);
    }
}
