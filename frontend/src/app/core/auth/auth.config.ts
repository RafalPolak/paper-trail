import { HttpBackend, HttpClient } from '@angular/common/http';
import { inject } from '@angular/core';
import {
  OpenIdConfiguration,
  StsConfigHttpLoader,
  StsConfigLoader,
} from 'angular-auth-oidc-client';
import { map } from 'rxjs';

/** Settings that differ per environment. nginx serves them as /config.json, so one image fits all. */
export interface RuntimeConfig {
  issuer: string;
}

export function toOidcConfig({ issuer }: RuntimeConfig): OpenIdConfiguration {
  return {
    authority: issuer,
    clientId: 'paper-trail-spa',
    responseType: 'code',
    scope: 'openid profile',
    redirectUrl: window.location.origin,
    postLogoutRedirectUri: window.location.origin,
    silentRenew: true,
    useRefreshToken: true,
    // Only calls to our own API carry the access token.
    secureRoutes: ['/api/'],
  };
}

export function oidcConfigLoader(): StsConfigLoader {
  // HttpBackend skips the interceptors. The token interceptor needs this configuration first.
  const http = new HttpClient(inject(HttpBackend));
  return new StsConfigHttpLoader(http.get<RuntimeConfig>('/config.json').pipe(map(toOidcConfig)));
}
