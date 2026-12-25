import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TaskPage, TaskScope, TaskSummary } from '../../api/models';
import { fakeSignIn } from '../../core/auth/session.testing';
import { Inbox } from './inbox';

const TASK: TaskSummary = {
  id: 'task-1',
  name: 'Answer enquiry',
  formKey: 'pt:answer-enquiry',
  reference: 'EN-2026-000001',
  title: 'Garden shed',
  createdAt: '2026-06-01T10:00:00Z',
  dueAt: '2026-06-04T10:00:00Z',
  claim: 'OPEN',
  highPriority: false,
};
const NOTHING: TaskPage = { items: [], total: 0 };

describe('Inbox', () => {
  afterEach(() => vi.useRealTimers());

  function render(tab?: string) {
    TestBed.configureTestingModule({ providers: [...fakeSignIn().providers, provideRouter([])] });
    const fixture = TestBed.createComponent(Inbox);
    fixture.componentRef.setInput('tab', tab);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const requests = (scope: TaskScope) =>
      http.match(
        (request) => request.url === '/api/tasks' && request.params.get('scope') === scope,
      );
    return {
      fixture,
      element: fixture.nativeElement as HTMLElement,
      requests,
      async respond(mine: TaskPage, groups: TaskPage) {
        requests('MINE')[0].flush(mine);
        requests('GROUPS')[0].flush(groups);
        await fixture.whenStable();
        fixture.detectChanges();
      },
    };
  }

  it('shows that it is loading', () => {
    expect(render().element.querySelector('[role=status]')).not.toBeNull();
  });

  it('lists group tasks with a link, a deadline and both counters', async () => {
    const { element, respond } = render('group');

    await respond(NOTHING, { items: [TASK], total: 1 });

    const row = element.querySelector('tbody tr');
    expect(row?.querySelector('a')?.getAttribute('href')).toBe('/tasks/task-1');
    expect(row?.textContent).toContain('Garden shed');
    expect(row?.textContent).toContain('EN-2026-000001');
    expect(row?.querySelector('pt-deadline')).not.toBeNull();
    expect([...element.querySelectorAll('.count')].map((c) => c.textContent)).toEqual(['0', '1']);
    expect(element.querySelector('.more')).toBeNull();
    expect(element.querySelector('pt-status-chip')).toBeNull();
  });

  it('points out tasks with a high priority', async () => {
    const { element, respond } = render('group');

    await respond(NOTHING, { items: [{ ...TASK, highPriority: true }], total: 1 });

    expect(element.querySelector('pt-status-chip')?.textContent).toBe('High priority');
  });

  it('manages without a deadline and says when there is more', async () => {
    const { element, respond } = render();

    await respond({ items: [{ ...TASK, dueAt: undefined }], total: 250 }, NOTHING);

    expect(element.querySelector('pt-deadline')).toBeNull();
    expect(element.textContent).toContain('Showing the 1 most urgent of 250 tasks.');
  });

  it('explains an empty desk and an empty group inbox differently', async () => {
    const { element, fixture, respond } = render();
    await respond(NOTHING, NOTHING);
    expect(element.textContent).toContain('No tasks on your desk');

    fixture.componentRef.setInput('tab', 'group');
    fixture.detectChanges();

    expect(element.textContent).toContain('all caught up');
  });

  it('offers to try again after a failure', async () => {
    const { element, fixture, requests } = render();
    requests('GROUPS')[0].flush(NOTHING);
    requests('MINE')[0].flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    fixture.detectChanges();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();
    fixture.detectChanges();

    await vi.waitFor(() => expect(requests('MINE').length).toBe(1));
  });

  it('refreshes on its own, and stops when the user leaves', async () => {
    vi.useFakeTimers();
    const { fixture, requests } = render();
    requests('MINE')[0].flush(NOTHING);
    requests('GROUPS')[0].flush(NOTHING);
    await vi.advanceTimersByTimeAsync(0);

    await vi.advanceTimersByTimeAsync(15_000);
    fixture.detectChanges();
    await vi.advanceTimersByTimeAsync(0);
    expect(requests('MINE').length).toBe(1);

    fixture.destroy();
    await vi.advanceTimersByTimeAsync(60_000);
    expect(requests('MINE').length).toBe(0);
  });
});
