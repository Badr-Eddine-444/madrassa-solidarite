package ma.emsi.madrassa.audit.exception;

import ma.emsi.madrassa.audit.controller.AuditQueryController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Format d'erreur commun (guide global §8) : ProblemDetail RFC 7807. */
@RestControllerAdvice
public class GlobalExceptionHandlerAudit {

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

    private ProblemDetail problem(HttpStatus status, String code, String message) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, message);
        pd.setProperty("code", code);
        return pd;
    }
}
