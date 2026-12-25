import { SiteVisit } from '../api/models';
import { render } from './render.testing';
import { VisitList } from './visit-list';

describe('VisitList', () => {
  it('shows planned visits and what was found on past ones', () => {
    const visits: SiteVisit[] = [
      {
        number: 1,
        visitAt: '2026-06-01T10:00:00Z',
        outcome: 'REMEDIABLE',
        report: 'The railing is loose.',
        assessment: 'The balcony itself is safe.',
      },
      { number: 2, visitAt: '2026-06-09T10:00:00Z' },
    ];

    const { element } = render(VisitList, { visits });

    const [past, planned] = element.querySelectorAll('li');
    expect(past.querySelector('.attention')?.textContent).toContain('Repairs needed');
    expect(past.textContent).toContain('The railing is loose.');
    expect(past.textContent).toContain('Engineer: The balcony itself is safe.');
    expect(planned.textContent).toContain('Planned');
    expect(planned.querySelectorAll('p').length).toBe(1);
  });
});
