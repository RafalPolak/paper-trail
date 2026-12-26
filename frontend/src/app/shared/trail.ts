import { Component, input } from '@angular/core';
import { TimelineEntry } from '../api/models';
import { formatDateTime } from './dates';

const APPLICANT_LABELS: Record<string, string> = {
  ENQUIRY_SUBMITTED: 'You sent your question',
  ENQUIRY_ANSWERED: 'A clerk wrote an answer',
  ANSWER_SENT: 'We emailed you the answer',
  APPLICATION_SUBMITTED: 'You submitted your application',
  AWAITING_PAYMENT: 'We asked you for the fee',
  FEE_PAID: 'You paid the fee',
  CANCELLED_UNPAID: 'We closed your application, because the fee never arrived',
  IN_DOCUMENT_CHECK: 'We started checking your documents',
  AWAITING_DOCUMENTS: 'We asked you for documents',
  DOCUMENTS_RESUBMITTED: 'You sent the documents',
  IN_REVIEW: 'Your documents are complete',
  DEPARTMENT_REVIEWED: 'A department looked at your project',
  AWAITING_INSPECTION: 'We started arranging a visit',
  VISIT_SCHEDULED: 'An inspector set a date',
  INSPECTION_REASSIGNED: 'We asked another team to visit',
  VISIT_RECORDED: 'The inspector visited the site',
  STRUCTURE_REVIEWED: 'An engineer assessed the structure',
  AWAITING_REMEDIATION: 'We asked you for repairs',
  REPAIRS_REPORTED: 'You told us the repairs are done',
  INSPECTION_FINISHED: 'The inspection is over',
  AWAITING_DECISION: 'We have everything we need to decide',
  APPROVED: 'We approved your project',
  PERMIT_SENT: 'We emailed you the permit',
  REJECTED: 'We rejected your application',
  APPEAL_FILED: 'You appealed',
  IN_APPEAL: 'We started checking your appeal',
  PANEL_ASSEMBLED: 'A panel looks at your appeal',
  APPEAL_UPHELD: 'Your appeal was successful',
  APPEAL_DISMISSED: 'Your appeal was dismissed',
  APPEAL_REMANDED: 'We decide again because of your appeal',
  APPEAL_INADMISSIBLE: 'Your appeal was not admissible',
  APPEAL_WITHDRAWN: 'You withdrew your appeal',
  REJECTED_FINAL: 'The rejection is final',
  RENEWAL_REMINDER_SENT: 'We reminded you that your permit expires soon',
  WITHDRAWN: 'You withdrew your application',
  FEE_REFUNDED: 'We returned your fee',
  REJECTED_INCOMPLETE: 'We rejected your application',
  PROFILE_SUBMITTED: 'You sent your details',
  IDENTITY_CONFIRMED: 'A clerk confirmed your identity',
  APPLICANT_VERIFIED: 'Your identity is verified',
  IDENTITY_REJECTED: 'A clerk could not confirm your identity',
  REJECTION_SENT: 'We emailed you the reason',
};

/** The same events, seen from the office. */
const STAFF_LABELS: Record<string, string> = {
  APPLICATION_SUBMITTED: 'Application submitted',
  AWAITING_PAYMENT: 'Fee requested',
  FEE_PAID: 'Fee paid',
  CANCELLED_UNPAID: 'Closed, because the fee never arrived',
  IN_DOCUMENT_CHECK: 'Document check started',
  AWAITING_DOCUMENTS: 'Documents requested',
  DOCUMENTS_RESUBMITTED: 'Documents sent again',
  REJECTED_INCOMPLETE: 'Rejected as incomplete',
  IN_REVIEW: 'Documents complete',
  DEPARTMENT_REVIEWED: 'Department reviewed the project',
  AWAITING_INSPECTION: 'Inspection requested',
  VISIT_SCHEDULED: 'Visit scheduled',
  INSPECTION_REASSIGNED: 'Inspection given to another team',
  VISIT_RECORDED: 'Findings recorded',
  STRUCTURE_REVIEWED: 'Structure assessed',
  AWAITING_REMEDIATION: 'Repairs requested',
  REPAIRS_REPORTED: 'Repairs reported',
  INSPECTION_FINISHED: 'Inspection finished',
  AWAITING_DECISION: 'Ready to decide',
  DECISION_MADE: 'Decision made',
  APPROVAL_SIGNED: 'Approval signed',
  APPROVAL_REFUSED: 'Approval refused',
  APPROVED: 'Approved',
  PERMIT_SENT: 'Permit sent',
  REJECTED: 'Rejected',
  APPEAL_FILED: 'Appeal filed',
  IN_APPEAL: 'Admissibility check started',
  ADMISSIBILITY_CHECKED: 'Admissibility checked',
  PANEL_ASSEMBLED: 'Panel assembled',
  VOTE_CAST: 'Vote cast',
  CHAIR_DECIDED: 'Chair decided',
  APPEAL_UPHELD: 'Appeal upheld',
  APPEAL_DISMISSED: 'Appeal dismissed',
  APPEAL_REMANDED: 'Sent back for a new decision',
  APPEAL_INADMISSIBLE: 'Appeal not admissible',
  APPEAL_WITHDRAWN: 'Appeal withdrawn by the applicant',
  REJECTED_FINAL: 'Rejection final',
  RENEWAL_REMINDER_SENT: 'Reminder about the end of the permit sent',
  RENEWAL_REMINDER_RETURNED: 'Reminder came back, the address is wrong',
  HOLDER_REACHED: 'Permit holder reached another way',
  HOLDER_NOT_REACHED: 'Permit holder not reached',
  REJECTION_SENT: 'Reason sent',
  WITHDRAWN: 'Withdrawn by the applicant',
  FEE_REFUNDED: 'Fee returned',
  OVERDUE_CASE_REVIEWED: 'Overdue case reviewed',
  MORATORIUM_ASSESSED: 'Moratorium assessed',
};

/** Actor of events that no person caused. */
const SYSTEM = 'system';

/** The paper trail of a case: what happened, in order. */
@Component({
  selector: 'pt-trail',
  template: `
    <ol>
      @for (entry of entries(); track $index) {
        <li>
          <span>{{ label(entry) }}</span>
          <span class="when">
            <time [attr.datetime]="entry.occurredAt">{{ formatDateTime(entry.occurredAt) }}</time>
            @if (entry.actor && entry.actor !== system) {
              by {{ entry.actor }}
            }
          </span>
        </li>
      }
    </ol>
  `,
  styleUrl: './trail.scss',
})
export class Trail {
  readonly entries = input.required<TimelineEntry[]>();
  /** Staff read about "the applicant", applicants about "you". */
  readonly forStaff = input(false);

  protected readonly system = SYSTEM;

  protected readonly formatDateTime = formatDateTime;

  protected label({ type }: TimelineEntry): string {
    return (this.forStaff() ? STAFF_LABELS : APPLICANT_LABELS)[type] ?? type;
  }
}
