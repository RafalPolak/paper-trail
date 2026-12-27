import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { EnvironmentProviders, Provider } from '@angular/core';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { BehaviorSubject, of } from 'rxjs';
import { vi } from 'vitest';
import { provideApiConfiguration } from '../../api/api-configuration';
import { Me } from '../../api/models';

/** A signed-in user for tests. */
export const FIONA: Me = {
  id: '42',
  username: 'fiona',
  displayName: 'Fiona Fire',
  roles: ['DEPT_REVIEWER'],
  groups: ['dept-fire'],
};

/** Replaces Keycloak in tests. Calls to our own API still go through HttpTestingController. */
export function fakeSignIn(isAuthenticated = true) {
  const oidc = {
    isAuthenticated$: new BehaviorSubject({ isAuthenticated }),
    logoff: vi.fn(() => of(null)),
  };
  const providers: (Provider | EnvironmentProviders)[] = [
    provideHttpClient(),
    provideHttpClientTesting(),
    provideApiConfiguration(''),
    { provide: OidcSecurityService, useValue: oidc },
  ];
  return { oidc, providers };
}
