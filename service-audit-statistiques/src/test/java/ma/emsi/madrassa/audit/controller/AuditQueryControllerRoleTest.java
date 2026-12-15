package ma.emsi.madrassa.audit.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Revue sécurité Sprint 6 : le rôle ADMIN doit matcher exactement. */
class AuditQueryControllerRoleTest {

    @Test
    void adminExact_reconnu() {
        assertThat(AuditQueryController.aRoleAdmin("ADMIN")).isTrue();
        assertThat(AuditQueryController.aRoleAdmin("admin")).isTrue();
        assertThat(AuditQueryController.aRoleAdmin("DONATEUR,ADMIN")).isTrue();
        assertThat(AuditQueryController.aRoleAdmin(" ADMIN , REPRESENTANT ")).isTrue();
    }

    @Test
    void roleContenantAdminMaisPasAdmin_refuse() {
        assertThat(AuditQueryController.aRoleAdmin("NOTADMIN")).isFalse();
        assertThat(AuditQueryController.aRoleAdmin("ADMINISTRATEUR")).isFalse();
        assertThat(AuditQueryController.aRoleAdmin("DONATEUR")).isFalse();
        assertThat(AuditQueryController.aRoleAdmin(null)).isFalse();
        assertThat(AuditQueryController.aRoleAdmin("")).isFalse();
    }
}
