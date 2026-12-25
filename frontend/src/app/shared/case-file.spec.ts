import { AttachedCaseFile } from './case-file';
import { answerCaseFile } from './case-file.testing';
import { render, SERVER_ERROR } from './render.testing';

describe('AttachedCaseFile', () => {
  it('shows what everybody else found out', async () => {
    const { element, http, settle } = render(AttachedCaseFile, { applicationId: 'a1' });
    expect(element.textContent).toContain('Loading the case file');

    answerCaseFile(http, {
      details: {
        notes: [
          {
            kind: 'MORATORIUM_AFFECTED',
            text: 'Wait for the dam.',
            author: 'sam',
            writtenAt: '2026-06-03T10:00:00Z',
          },
          {
            kind: 'MORATORIUM_NOT_AFFECTED',
            text: 'Far from the river.',
            author: 'sam',
            writtenAt: '2026-06-04T10:00:00Z',
          },
        ],
      },
      reviews: [
        {
          department: 'FIRE',
          recommendation: 'APPROVE',
          comments: 'Two exits.',
          reviewer: 'fiona',
          reviewedAt: '2026-06-02T10:00:00Z',
        },
        {
          department: 'HERITAGE',
          recommendation: 'REJECT',
          comments: 'Wrong roof.',
          reviewer: 'hannah',
          reviewedAt: '2026-06-02T11:00:00Z',
        },
      ],
      visits: [{ number: 1, visitAt: '2026-06-05T10:00:00Z', outcome: 'PASS', report: 'Fine.' }],
      appeals: [
        {
          grounds: 'The first inspector was wrong.',
          filedAt: '2026-06-08T10:00:00Z',
          outcome: 'REMANDED',
          reasons: [],
          votes: [],
        },
      ],
    });
    await settle();

    const [warning, reassurance] = element.querySelectorAll('.note');
    expect(warning.textContent).toContain('A moratorium affects this case');
    expect(warning.textContent).toContain('Wait for the dam.');
    expect(warning.classList).not.toContain('quiet');
    expect(reassurance.classList).toContain('quiet');
    expect(element.querySelector('ul .good')?.textContent).toBe('Approve');
    expect(element.querySelector('ul .bad')?.textContent).toBe('Reject');
    expect(element.textContent).toContain('hannah');
    expect(element.querySelector('pt-visit-list')?.textContent).toContain('Fine.');
    expect(element.querySelector('pt-appeal-view')?.textContent).toContain('inspector was wrong');
    expect(element.querySelector('pt-stored-file')?.textContent).toContain('plan.pdf');
    expect(element.textContent).toContain('Not sent yet');
    expect(element.querySelector('a')?.getAttribute('href')).toBe('/cases/a1');
  });

  it('leaves out what is not there yet', async () => {
    const { element, http, settle } = render(AttachedCaseFile, { applicationId: 'a1' });
    // An open appeal is shown by the form next to it.
    answerCaseFile(http, {
      appeals: [
        { grounds: 'Look again.', filedAt: '2026-06-08T10:00:00Z', reasons: [], votes: [] },
      ],
    });
    await settle();

    expect([...element.querySelectorAll('h2')].map((h) => h.textContent)).toEqual(['Documents']);
  });

  it('offers to try again after a failure', async () => {
    const { element, fixture, http, settle } = render(AttachedCaseFile, { applicationId: 'a1' });
    http.expectOne('/api/cases/a1').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/cases/a1');
    });
  });
});
