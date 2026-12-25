import { Component, input } from '@angular/core';
import { TimelineEntry } from '../api/models';
import { formatDateTime } from './dates';

const LABELS: Record<string, string> = {
  ENQUIRY_SUBMITTED: 'You sent your question',
  ENQUIRY_ANSWERED: 'A clerk wrote an answer',
  ANSWER_SENT: 'We emailed you the answer',
  APPLICATION_SUBMITTED: 'You submitted your application',
  IN_DOCUMENT_CHECK: 'We started checking your documents',
  AWAITING_DOCUMENTS: 'We asked you for documents',
  DOCUMENTS_RESUBMITTED: 'You sent the documents',
  IN_REVIEW: 'Your documents are complete',
  AWAITING_INSPECTION: 'We started arranging a visit',
  VISIT_SCHEDULED: 'An inspector set a date',
  INSPECTION_REASSIGNED: 'We asked another team to visit',
  VISIT_RECORDED: 'The inspector visited the site',
  STRUCTURE_REVIEWED: 'An engineer assessed the structure',
  AWAITING_REMEDIATION: 'We asked you for repairs',
  REPAIRS_REPORTED: 'You told us the repairs are done',
  AWAITING_DECISION: 'We have everything we need to decide',
  REJECTED_INCOMPLETE: 'We rejected your application',
  PROFILE_SUBMITTED: 'You sent your details',
  IDENTITY_CONFIRMED: 'A clerk confirmed your identity',
  APPLICANT_VERIFIED: 'Your identity is verified',
  IDENTITY_REJECTED: 'A clerk could not confirm your identity',
  REJECTION_SENT: 'We emailed you the reason',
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
