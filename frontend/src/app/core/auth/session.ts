import { inject, Injectable, resource } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { map } from 'rxjs';
import { Api } from '../../api/api';
import { getMe } from '../../api/functions';

/** The signed-in user, as our backend sees them. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly oidc = inject(OidcSecurityService);
  private readonly api = inject(Api);

  private readonly signedIn = toSignal(
    this.oidc.isAuthenticated$.pipe(map(({ isAuthenticated }) => isAuthenticated)),
    { initialValue: false },
  );

  readonly me = resource({
    params: () => (this.signedIn() ? {} : undefined),
    loader: () => this.api.invoke(getMe),
  });

  signOut(): void {
    this.oidc.logoff().subscribe();
  }
}
