import { render, SERVER_ERROR } from '../../shared/render.testing';
import { Moratoriums } from './moratoriums';

const URL = '/api/admin/moratoriums';
const REASON = 'No new buildings near the river until the dam is repaired.';

describe('Moratoriums', () => {
  async function open() {
    const page = render(Moratoriums);
    page.http.expectOne(URL).flush([]);
    await page.settle();
    const click = (label: string) => {
      [...page.element.querySelectorAll('button')]
        .find((b) => b.textContent?.trim() === label)
        ?.click();
      page.fixture.detectChanges();
    };
    return { ...page, click };
  }

  it('declares a moratorium only after a second click', async () => {
    const { click, element, fixture, http, settle, write } = await open();
    expect(element.textContent).toContain('None yet.');

    write('textarea', `  ${REASON}  `);
    click('Declare moratorium');
    expect(element.textContent).toContain("You can't take that back.");
    click('Not yet');
    http.expectNone({ url: URL, method: 'POST' });
    click('Declare moratorium');
    click('Yes, declare it');

    const request = http.expectOne({ url: URL, method: 'POST' });
    expect(request.request.body).toEqual({ reason: REASON });
    request.flush(null);
    await vi.waitFor(() => {
      fixture.detectChanges();
      http
        .expectOne({ url: URL, method: 'GET' })
        .flush([{ reason: REASON, declaredBy: 'adam', declaredAt: '2026-06-01T10:00:00Z' }]);
    });
    await settle();
    expect(element.querySelector('li')?.textContent).toContain('by adam');
    expect(element.querySelector('textarea')?.value).toBe('');
  });

  it('asks for a reason', async () => {
    const { click, element, http } = await open();

    click('Declare moratorium');
    click('Yes, declare it');

    http.expectNone({ url: URL, method: 'POST' });
    expect(element.querySelector('mat-error')?.textContent).toContain('10 characters');
  });

  it('keeps the text when declaring fails', async () => {
    const { click, element, http, settle, write } = await open();
    write('textarea', REASON);

    click('Declare moratorium');
    click('Yes, declare it');
    http.expectOne({ url: URL, method: 'POST' }).flush(null, SERVER_ERROR);
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('went wrong');
    expect(element.querySelector('textarea')?.value).toBe(REASON);
  });

  it('offers to try again when the list cannot be loaded', async () => {
    const { element, fixture, http, settle } = render(Moratoriums);
    http.expectOne(URL).flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne(URL);
    });
  });
});
