import { HttpErrorResponse } from '@angular/common/http';
import { Problem } from '../api/models';

/** For answers that never reach our own code, so they have no explanation. The rest is our fault. */
const EXPLANATIONS: Partial<Record<number, string>> = {
  0: "We can't reach the server. Check your connection and try again.",
  400: 'Some of what you entered is not valid. Nothing was changed. Please check it and try again.',
  401: 'You are not signed in any more. Reload the page to sign in again.',
  403: 'You may not do this. Ask an administrator if you think you should.',
  413: 'This file is too large.',
};

/** The sentence to show when a request failed. Our API sends one for everything a user can cause. */
export function problemMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const problem = readProblem(error.error);
    if (problem?.code && problem.detail) {
      return problem.detail;
    }
    const explanation = EXPLANATIONS[error.status];
    if (explanation) {
      return explanation;
    }
  }
  return 'Something went wrong on our side. Nothing was changed. Please try again.';
}

/** Angular only parses errors of calls that return JSON. For all others, the body is still text. */
function readProblem(body: unknown): Partial<Problem> | null {
  if (typeof body !== 'string') {
    return body as Partial<Problem> | null;
  }
  try {
    return JSON.parse(body) as Partial<Problem> | null;
  } catch {
    return null;
  }
}
