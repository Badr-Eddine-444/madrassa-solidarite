package ma.emsi.madrassa.dons.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Injecte l'utilisateur courant résolu depuis les en-têtes Gateway (transitoire). */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface UtilisateurConnecte {}
