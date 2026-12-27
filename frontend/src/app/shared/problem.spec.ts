import { HttpErrorResponse } from '@angular/common/http';
import { problemMessage } from './problem';

describe('problemMessage', () => {
  it('shows the explanation from our API', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: { code: 'TASK_ALREADY_CLAIMED', detail: 'A colleague has just taken this task.' },
    });

    expect(problemMessage(error)).toBe('A colleague has just taken this task.');
  });

  it('also reads it from calls without a response body, which deliver plain text', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: '{"code": "TASK_ALREADY_CLAIMED", "detail": "A colleague has just taken this task."}',
    });

    expect(problemMessage(error)).toBe('A colleague has just taken this task.');
  });

  it('explains a lost connection', () => {
    expect(problemMessage(new HttpErrorResponse({ status: 0 }))).toContain("can't reach");
  });

  it.each([
    [400, 'not valid'],
    [401, 'not signed in any more'],
    [403, 'may not do this'],
    [413, 'too large'],
  ])('explains an answer with the status %i, which has no text of its own', (status, text) => {
    expect(problemMessage(new HttpErrorResponse({ status, error: { status } }))).toContain(text);
  });

  it.each([
    ['technical details', new HttpErrorResponse({ status: 500, error: { detail: 'NullPointer' } })],
    ['an error page from a proxy', new HttpErrorResponse({ status: 502, error: '<html>' })],
    ['an empty response', new HttpErrorResponse({ status: 502 })],
    ['a programming error', new TypeError('x is undefined')],
  ])('hides %s', (_, error) => {
    expect(problemMessage(error)).toBe(
      'Something went wrong on our side. Nothing was changed. Please try again.',
    );
  });
});
