import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Me } from '../../api/models';
import { FIONA, fakeSignIn } from '../../core/auth/session.testing';
import { Home } from './home';

describe('Home', () => {
  function render() {
    TestBed.configureTestingModule({ providers: fakeSignIn().providers });
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    return {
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

  it('greets the user and lists their roles and task groups', async () => {
    const { element, respond } = render();

    await respond(FIONA);

    expect(element.textContent).toContain('Welcome, Fiona Fire');
    expect(element.textContent).toContain('Department reviewer');
    expect(element.textContent).toContain('dept-fire');
  });

  it('explains when a user has no roles or groups', async () => {
    const { element, respond } = render();

    await respond({ ...FIONA, roles: [], groups: [] });

    expect(element.textContent).toContain('None yet');
    expect(element.textContent).not.toContain('Task groups');
  });

  it('offers to try again when the profile cannot be loaded', async () => {
    const { element, fail, retry } = render();

    await fail();

    expect(element.querySelector('[role=alert]')?.textContent).toContain("couldn't load");
    await retry();
  });
});
