import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { autoLoginPartialRoutesGuard } from 'angular-auth-oidc-client';
import { App } from './app';
import { appConfig } from './app.config';
import { routes } from './app.routes';
import { FIONA, fakeSignIn } from './core/auth/session.testing';

describe('App', () => {
  it('hides the account menu until someone is signed in', () => {
    TestBed.configureTestingModule({
      providers: [...fakeSignIn(false).providers, provideRouter([])],
    });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    TestBed.inject(HttpTestingController).expectNone('/api/me');
    expect((fixture.nativeElement as HTMLElement).querySelector('button')).toBeNull();
  });

  it('shows who is signed in and signs them out', async () => {
    const { oidc, providers } = fakeSignIn();
    TestBed.configureTestingModule({ providers: [...providers, provideRouter([])] });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/api/me').flush(FIONA);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('.user')?.textContent).toBe('Fiona Fire');
    element.querySelector('button')?.click();

    expect(oidc.logoff).toHaveBeenCalledOnce();
  });
});

describe('routes', () => {
  it('require signing in', () => {
    expect(appConfig.providers.length).toBeGreaterThan(0);
    expect(routes[0].canActivate).toEqual([autoLoginPartialRoutesGuard]);
  });

  it('send unknown addresses to the home page', async () => {
    TestBed.configureTestingModule({
      providers: [
        ...fakeSignIn().providers,
        provideRouter(routes.map((route) => ({ ...route, canActivate: [] }))),
      ],
    });

    const harness = await RouterTestingHarness.create('/no-such-page');

    expect(TestBed.inject(Router).url).toBe('/');
    expect(harness.routeNativeElement?.tagName).toBe('PT-HOME');
  });
});
