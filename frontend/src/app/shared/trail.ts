import { Component, input } from '@angular/core';
import { TimelineEntry } from '../api/models';
import { formatDateTime } from './dates';

const LABELS: Record<string, string> = {
  ENQUIRY_SUBMITTED: 'You sent your question',
  ENQUIRY_ANSWERED: 'A clerk wrote an answer',
  ANSWER_SENT: 'We emailed you the answer',
};

/** The paper trail of a case: what happened, in order. */
@Component({
  selector: 'pt-trail',
  template: `
    <ol>
      @for (entry of entries(); track $index) {
        <li>
          <span>{{ label(entry) }}</span>
          <time [attr.datetime]="entry.occurredAt">{{ formatDateTime(entry.occurredAt) }}</time>
        </li>
      }
    </ol>
  `,
  styleUrl: './trail.scss',
})
export class Trail {
  readonly entries = input.required<TimelineEntry[]>();

  protected readonly formatDateTime = formatDateTime;

  protected label({ type }: TimelineEntry): string {
    return LABELS[type] ?? type;
  }
}
