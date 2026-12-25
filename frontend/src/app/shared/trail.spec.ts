import { TestBed } from '@angular/core/testing';
import { Trail } from './trail';

describe('Trail', () => {
  it('tells the story in order, in plain words', () => {
    const fixture = TestBed.createComponent(Trail);
    fixture.componentRef.setInput('entries', [
      { type: 'ENQUIRY_SUBMITTED', occurredAt: '2026-06-01T10:00:00Z' },
      { type: 'SOMETHING_NEW', occurredAt: '2026-06-02T10:00:00Z' },
    ]);
    fixture.detectChanges();

    const entries = [
      ...(fixture.nativeElement as HTMLElement).querySelectorAll('li > span:first-child'),
    ];

    expect(entries.map((entry) => entry.textContent)).toEqual([
      'You sent your question',
      'SOMETHING_NEW',
    ]);
  });

  it('uses the words of the office for staff, and says who did it', () => {
    const fixture = TestBed.createComponent(Trail);
    fixture.componentRef.setInput('forStaff', true);
    fixture.componentRef.setInput('entries', [
      { type: 'VISIT_RECORDED', occurredAt: '2026-06-01T10:00:00Z', actor: 'ivan' },
      { type: 'INSPECTION_FINISHED', occurredAt: '2026-06-01T10:00:00Z', actor: 'system' },
    ]);
    fixture.detectChanges();

    const [visit, end] = (fixture.nativeElement as HTMLElement).querySelectorAll('li');
    expect(visit.textContent).toContain('Findings recorded');
    expect(visit.textContent).toContain('by ivan');
    expect(end.textContent).toContain('Inspection finished');
    expect(end.textContent).not.toContain('system');
  });
});
