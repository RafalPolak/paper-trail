import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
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

  it('lets people with a keyboard skip the navigation', () => {
    TestBed.configureTestingModule({ providers: [...fakeSignIn().providers, provideRouter([])] });
    const fixture = TestBed.createComponent(App);
    const element = fixture.nativeElement as HTMLElement;
    document.body.append(element);
    fixture.detectChanges();

    element.querySelector<HTMLAnchorElement>('.skip')?.click();

    expect(document.activeElement?.tagName).toBe('MAIN');
    element.remove();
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
    expect([...element.querySelectorAll('nav a')].map((a) => a.textContent?.trim())).toEqual([
      'Inbox',
      'Cases',
    ]);
    element.querySelector('button')?.click();

    expect(oidc.logoff).toHaveBeenCalledOnce();
  });
});

describe('routes', () => {
  it('require signing in', () => {
    expect(appConfig.providers.length).toBeGreaterThan(0);
    expect(routes[0].canActivate).toEqual([autoLoginPartialRoutesGuard]);
  });

  function open(address: string) {
    TestBed.configureTestingModule({
      providers: [
        ...fakeSignIn().providers,
        provideRouter(
          routes.map((route) => ({ ...route, canActivate: [] })),
          withComponentInputBinding(),
        ),
      ],
    });
    return RouterTestingHarness.create(address);
  }

  it.each([
    ['/', 'PT-HOME'],
    ['/inbox', 'PT-INBOX'],
    ['/tasks/1', 'PT-TASK-PAGE'],
    ['/applications', 'PT-APPLICATION-LIST'],
    ['/applications/new', 'PT-APPLICATION-FORM'],
    ['/applications/1', 'PT-APPLICATION-PAGE'],
    ['/applications/1/edit', 'PT-APPLICATION-FORM'],
    ['/profile', 'PT-PROFILE-PAGE'],
    ['/enquiries', 'PT-ENQUIRY-LIST'],
    ['/enquiries/new', 'PT-NEW-ENQUIRY'],
    ['/enquiries/1', 'PT-ENQUIRY-PAGE'],
    ['/cases', 'PT-CASE-LIST'],
    ['/cases/1', 'PT-CASE-PAGE'],
    ['/admin/processes', 'PT-PROCESS-LIST'],
    ['/admin/processes/pt-enquiry', 'PT-PROCESS-INSTANCES'],
    ['/admin/cases/1', 'PT-MONITORED-CASE'],
    ['/admin/renewals', 'PT-RENEWAL-SCANS'],
    ['/admin/moratoriums', 'PT-MORATORIUMS'],
    ['/no-such-page', 'PT-HOME'],
  ])('open %s as %s', async (address, page) => {
    const harness = await open(address);

    expect(harness.routeNativeElement?.tagName).toBe(page);
  });
});
