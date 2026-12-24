import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Me } from '../../api/models';
import { FIONA, fakeSignIn } from '../../core/auth/session.testing';
import { Home } from './home';

describe('Home', () => {
  function render() {
    TestBed.configureTestingModule({ providers: [...fakeSignIn().providers, provideRouter([])] });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    return {
      navigate,
      element: fixture.nativeElement as HTMLElement,
      async respond(me: Me) {
        http.expectOne('/api/me').flush(me);
        await fixture.whenStable();
      },
      async fail() {
        http.expectOne('/api/me').flush(null, { status: 500, statusText: 'Server Error' });
        await fixture.whenStable();
      },
      async retry() {
        (fixture.nativeElement as HTMLElement).querySelector('button')?.click();
        await vi.waitFor(() => {
          fixture.detectChanges();
          expect(http.match('/api/me').length).toBe(1);
        });
      },
    };
  }

  it('shows progress while the profile loads', () => {
    expect(render().element.querySelector('mat-progress-bar')).not.toBeNull();
  });

  it('sends people straight to their work', async () => {
    const { navigate, respond } = render();

    await respond(FIONA);

    expect(navigate).toHaveBeenCalledWith('/inbox', { replaceUrl: true });
  });

  it('greets users who have no work here yet', async () => {
    const { element, navigate, respond } = render();

    await respond({ ...FIONA, displayName: 'Adam Admin', roles: ['ADMIN'], groups: [] });

    expect(element.textContent).toContain('Welcome, Adam Admin');
    expect(element.textContent).toContain('Administrator');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('explains when a user has no roles', async () => {
    const { element, respond } = render();

    await respond({ ...FIONA, roles: [], groups: [] });

    expect(element.textContent).toContain('None yet');
  });

  it('offers to try again when the profile cannot be loaded', async () => {
    const { element, fail, retry } = render();

    await fail();

    expect(element.querySelector('[role=alert]')?.textContent).toContain("couldn't load");
    await retry();
  });
});
