import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { NotificationService } from '../../shared/services/notification.service';
import { AuthService } from './auth.service';

export const jwtInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const notificationService = inject(NotificationService);

  const isApiRequest = req.url.startsWith(environment.apiUrl);
  const isAuthEndpoint =
    req.url.includes('/auth/connexion') || req.url.includes('/auth/inscription');
  const token = authService.getToken();

  const outgoingReq =
    isApiRequest && token
      ? req.clone({
          setHeaders: {
            Authorization: `Bearer ${token}`,
          },
        })
      : req;

  return next(outgoingReq).pipe(
    catchError((error: unknown) => {
      if (isApiRequest && error instanceof HttpErrorResponse) {
        if (error.status === 401 && !isAuthEndpoint) {
          authService.deconnexion();
          notificationService.error(
            'Votre session a expiré ou est invalide. Veuillez vous reconnecter.'
          );
          router.navigate(['/connexion']);
        } else if (error.status === 403 && !isAuthEndpoint) {
          const message =
            error.error?.message ||
            "Accès refusé : vous n'avez pas les permissions nécessaires.";
          notificationService.error(message);
        }
      }
      return throwError(() => error);
    })
  );
};
