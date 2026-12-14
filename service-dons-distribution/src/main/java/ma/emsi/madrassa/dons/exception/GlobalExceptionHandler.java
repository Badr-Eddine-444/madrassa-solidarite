package ma.emsi.madrassa.dons.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Format d'erreur commun (guide global §8 / RM-12) : ProblemDetail RFC 7807
 * avec les champs timestamp, status, code, message, path.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RessourceIntrouvableException.class)
    ProblemDetail onNotFound(RessourceIntrouvableException ex) {
        return problem(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE", ex.getMessage());
    }

    @ExceptionHandler(ConflitMetierException.class)
    ProblemDetail onConflict(ConflitMetierException ex) {
        return problem(HttpStatus.CONFLICT, "CONFLIT_METIER", ex.getMessage());
    }

    @ExceptionHandler(QuantiteDepasseeException.class)
    ProblemDetail onQuantityOverflow(QuantiteDepasseeException ex) {
        return problem(HttpStatus.CONFLICT, "QUANTITE_DEPASSE", ex.getMessage());
    }

    @ExceptionHandler(RegleMetierException.class)
    ProblemDetail onUnprocessable(RegleMetierException ex) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "REGLE_METIER", ex.getMessage());
    }

    @ExceptionHandler(AccesRefuseException.class)
    ProblemDetail onForbidden(AccesRefuseException ex) {
        return problem(HttpStatus.FORBIDDEN, "ACCES_REFUSE", ex.getMessage());
    }

    @ExceptionHandler(AuthentificationRequiseException.class)
    ProblemDetail onUnauthorized(AuthentificationRequiseException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", ex.getMessage());
    }

    @ExceptionHandler(ServiceIndisponibleException.class)
    ProblemDetail onUnavailable(ServiceIndisponibleException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_INDISPONIBLE", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail onValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .findFirst()
                .orElse("Données invalides");
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION", detail);
    }

    private ProblemDetail problem(HttpStatus status, String code, String message) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, message);
        pd.setProperty("code", code);
        return pd;
    }
}
