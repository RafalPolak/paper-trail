import { RenewalScan } from '../../api/models';
import { render, SERVER_ERROR } from '../../shared/render.testing';
import { RenewalScans } from './renewal-scans';

const URL = '/api/admin/renewal-scans';
const SCAN: RenewalScan = { id: 's1', startedAt: '2026-06-01T05:00:00Z', found: 0 };

describe('RenewalScans', () => {
  it('tells what came out of every search', async () => {
    const { element, http, settle } = render(RenewalScans);
    expect(element.querySelector('.skeleton')).not.toBeNull();

    http.expectOne(URL).flush([
      { ...SCAN, id: 's4', startedBy: 'adam', found: 2 },
      {
        ...SCAN,
        id: 's3',
        found: 4,
        emailed: 2,
        reached: 1,
        notReached: 1,
        finishedAt: '2026-06-02T05:00:00Z',
      },
      {
        ...SCAN,
        id: 's2',
        found: 1,
        emailed: 1,
        reached: 0,
        notReached: 0,
        finishedAt: '2026-06-01T05:01:00Z',
      },
      { ...SCAN, finishedAt: '2026-06-01T05:00:00Z' },
    ]);
    await settle();

    const [running, mixed, simple, empty] = element.querySelectorAll('li');
    expect(running.textContent).toContain('2 permits expire soon. We are still informing');
    expect(running.textContent).toContain('Started by adam');
    expect(running.querySelector('.attention')?.textContent).toBe('In progress');
    expect(mixed.textContent).toContain('2 by email, 1 reached by a clerk, 1 not reached.');
    expect(mixed.textContent).toContain('Daily search');
    expect(simple.textContent).toContain('1 permit expires soon. Holders informed: 1 by email.');
    expect(empty.textContent).toContain('Nobody had to be reminded.');
    expect(empty.querySelector('.good')?.textContent).toBe('Finished');
  });

  it('starts a search and shows it', async () => {
    const { element, fixture, http, settle } = render(RenewalScans);
    http.expectOne(URL).flush([]);
    await settle();
    expect(element.querySelector('.empty')?.textContent).toContain('No search yet.');

    element.querySelector('button')?.click();
    http.expectOne({ url: URL, method: 'POST' }).flush(null);
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne({ url: URL, method: 'GET' }).flush([{ ...SCAN, startedBy: 'adam' }]);
    });
    await settle();

    expect(element.querySelectorAll('li').length).toBe(1);
  });

  it('explains when a search cannot be started', async () => {
    const { element, http, settle } = render(RenewalScans);
    http.expectOne(URL).flush([]);
    await settle();

    element.querySelector('button')?.click();
    http.expectOne({ url: URL, method: 'POST' }).flush(null, SERVER_ERROR);
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('went wrong');
  });

  it('offers to try again when the list cannot be loaded', async () => {
    const { element, fixture, http, settle } = render(RenewalScans);
    http.expectOne(URL).flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne(URL);
    });
  });

  it('refreshes on its own until the page is closed', () => {
    vi.useFakeTimers();
    try {
      const { fixture } = render(RenewalScans);
      const cleared = vi.spyOn(globalThis, 'clearInterval');

      vi.advanceTimersByTime(5_000);
      fixture.destroy();

      expect(cleared).toHaveBeenCalled();
    } finally {
      vi.useRealTimers();
    }
  });
});
