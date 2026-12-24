import { HttpErrorResponse } from '@angular/common/http';
import { Problem } from '../api/models';

/** The sentence to show when a request failed. Our API sends one for everything a user can cause. */
export function problemMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const problem = readProblem(error.error);
    if (problem?.code && problem.detail) {
      return problem.detail;
    }
    if (error.status === 0) {
      return "We can't reach the server. Check your connection and try again.";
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
