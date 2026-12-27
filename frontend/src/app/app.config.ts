import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import {
  authInterceptor,
  provideAuth,
  StsConfigLoader,
  withAppInitializerAuthCheck,
} from 'angular-auth-oidc-client';
import { provideApiConfiguration } from './api/api-configuration';
import { routes } from './app.routes';
import { oidcConfigLoader } from './core/auth/auth.config';

/** Everything the application needs once: routes, the generated API client and sign-in. */
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(withInterceptors([authInterceptor()])),
    provideApiConfiguration(''),
    provideAuth(
      { loader: { provide: StsConfigLoader, useFactory: oidcConfigLoader } },
      withAppInitializerAuthCheck(),
    ),
  ],
};
