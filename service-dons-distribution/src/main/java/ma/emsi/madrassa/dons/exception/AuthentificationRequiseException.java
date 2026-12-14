package ma.emsi.madrassa.dons.exception;

/** Utilisateur non authentifié / identité absente (HTTP 401). */
public class AuthentificationRequiseException extends RuntimeException {

    public AuthentificationRequiseException(String message) {
        super(message);
    }
}
