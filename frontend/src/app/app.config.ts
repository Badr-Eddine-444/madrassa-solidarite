import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';

import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // Sprint 6 : HttpClient actif pour les écrans du périmètre dons/affectations/
    // réceptions/audit. Aucun intercepteur n'est attaché : jwtInterceptor est
    // encore un stub collectif (core/auth) — l'équipe le branchera ici.
    provideHttpClient()
  ]
};
