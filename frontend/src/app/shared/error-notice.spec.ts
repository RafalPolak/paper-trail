import { TestBed } from '@angular/core/testing';
import { ErrorNotice } from './error-notice';

describe('ErrorNotice', () => {
  function render(retryLabel?: string) {
    const fixture = TestBed.createComponent(ErrorNotice);
    fixture.componentRef.setInput('error', new Error('boom'));
    fixture.componentRef.setInput('retryLabel', retryLabel);
    const retry = vi.fn();
    fixture.componentInstance.retry.subscribe(retry);
    fixture.detectChanges();
    return { element: fixture.nativeElement as HTMLElement, retry };
  }

  it('announces the problem and offers a way out', () => {
    const { element, retry } = render('Try again');

    expect(element.querySelector('[role=alert]')?.textContent).toContain('Something went wrong');
    element.querySelector('button')?.click();

    expect(retry).toHaveBeenCalledOnce();
  });

  it('has no button when trying again makes no sense', () => {
    expect(render().element.querySelector('button')).toBeNull();
  });
});
