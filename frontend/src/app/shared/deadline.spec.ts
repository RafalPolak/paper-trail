import { TestBed } from '@angular/core/testing';
import { Deadline } from './deadline';

const NOON = Date.parse('2026-06-01T12:00:00Z');
const MINUTE = 60_000;
const HOUR = 60 * MINUTE;

describe('Deadline', () => {
  beforeEach(() => vi.useFakeTimers({ now: NOON }));
  afterEach(() => vi.useRealTimers());

  function render(distance: number) {
    const fixture = TestBed.createComponent(Deadline);
    fixture.componentRef.setInput('at', new Date(NOON + distance).toISOString());
    fixture.detectChanges();
    const time = (fixture.nativeElement as HTMLElement).querySelector('time');
    return { fixture, time };
  }

  it.each([
    [30_000, 'Due now'],
    [5 * MINUTE, 'Due in 5 minutes'],
    [3 * HOUR, 'Due in 3 hours'],
    [47 * HOUR, 'Due in 47 hours'],
    [72 * HOUR, 'Due in 3 days'],
    [-2 * HOUR, 'Overdue, due 2 hours ago'],
  ])('describes %d ms from now as "%s"', (distance, expected) => {
    expect(render(distance).time?.textContent).toBe(expected);
  });

  it('turns overdue while the page stays open', () => {
    const { fixture, time } = render(MINUTE);
    expect(time?.classList).not.toContain('overdue');

    vi.advanceTimersByTime(2 * MINUTE);
    fixture.detectChanges();

    expect(time?.classList).toContain('overdue');
  });

  it('stops counting when it disappears', () => {
    const { fixture } = render(MINUTE);
    const stop = vi.spyOn(globalThis, 'clearInterval');

    fixture.destroy();

    expect(stop).toHaveBeenCalledOnce();
  });
});
