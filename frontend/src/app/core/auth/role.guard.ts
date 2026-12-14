import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { NotificationService } from '../../shared/services/notification.service';
import { RoleCode } from '../models/auth.models';
import { AuthService } from './auth.service';

export const roleGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const notificationService = inject(NotificationService);

  if (!authService.isAuthenticated()) {
    return router.createUrlTree(['/connexion'], {
      queryParams: { redirect: state.url },
    });
  }

  const requiredRoles = (route.data?.['roles'] as RoleCode[] | undefined) ?? [];
  if (requiredRoles.length === 0 || authService.hasAnyRole(requiredRoles)) {
    return true;
  }

  notificationService.error("Accès refusé : vous n'avez pas le rôle requis pour cette page.");
  return router.createUrlTree(['/besoins']);
};
