package ma.emsi.madrassa.audit.exception;

import ma.emsi.madrassa.audit.controller.AuditQueryController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Format d'erreur commun (guide global §8) : ProblemDetail RFC 7807. */
@RestControllerAdvice
public class GlobalExceptionHandlerAudit {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandlerAudit.class);

    @ExceptionHandler(AuditQueryController.AccesRefuseAuditException.class)
    ProblemDetail onForbidden(AuditQueryController.AccesRefuseAuditException ex) {
        return problem(HttpStatus.FORBIDDEN, "ACCES_REFUSE", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail onValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .findFirst()
                .orElse("Données invalides");
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION", detail);
    }

    /**
     * Filet de sécurité : toute erreur technique (SQL, mapping…) renvoie un
     * ProblemDetail 500 explicite au lieu d'une stack trace nue — l'écran
     * frontend peut l'afficher proprement et proposer « réessayer ».
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail onUnexpected(Exception ex) {
        LOG.error("Erreur technique inattendue dans service-audit-statistiques", ex);
        return problem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERREUR_TECHNIQUE",
                "Erreur technique du service audit : " + ex.getClass().getSimpleName());
    }

    private ProblemDetail problem(HttpStatus status, String code, String message) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, message);
        pd.setProperty("code", code);
        return pd;
    }
}
