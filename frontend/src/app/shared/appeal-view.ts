import { Component, input } from '@angular/core';
import { Appeal, AppealOutcome } from '../api/models';
import { formatDateTime } from './dates';
import { StatusChip } from './status-chip';
import { Tone } from './tone';
import { VoteList } from './vote-list';

const OUTCOMES: Record<AppealOutcome, { label: string; tone: Tone }> = {
  UPHELD: { label: 'Approved after all', tone: 'good' },
  DISMISSED: { label: 'Rejection confirmed', tone: 'bad' },
  REMANDED: { label: 'To be decided again', tone: 'good' },
  INADMISSIBLE: { label: 'Not admissible', tone: 'bad' },
  WITHDRAWN: { label: 'Withdrawn', tone: 'neutral' },
};

/** An appeal and how it ended. Staff also see the votes. */
@Component({
  selector: 'pt-appeal-view',
  imports: [StatusChip, VoteList],
  template: `
    @let decided = appeal().outcome;
    <p class="when">
      <time [attr.datetime]="appeal().filedAt">{{ formatDateTime(appeal().filedAt) }}</time>
      @if (decided) {
        <pt-status-chip [tone]="outcomes[decided].tone">{{
          outcomes[decided].label
        }}</pt-status-chip>
      } @else {
        <pt-status-chip>Open</pt-status-chip>
      }
    </p>
    <p>{{ appeal().grounds }}</p>
    @if (appeal().votes.length > 0) {
      <h3>Votes</h3>
      <pt-vote-list [votes]="appeal().votes" />
    } @else if (appeal().reasons.length > 0) {
      <h3>Why it ended like this</h3>
      @for (reason of appeal().reasons; track $index) {
        <p>{{ reason }}</p>
      }
    }
  `,
  styles: `
    :host {
      display: block;
      padding: 0.75rem 0;
      border-top: 1px solid var(--mat-sys-outline-variant);
    }

    p {
      margin: 0.25rem 0 0;
      max-width: 65ch;
      overflow-wrap: anywhere;
      white-space: pre-line;
    }

    h3 {
      margin: 0.75rem 0 0;
      font: inherit;
      font-weight: 600;
    }

    .when {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.25rem 1rem;
      margin: 0;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
  `,
})
export class AppealView {
  readonly appeal = input.required<Appeal>();

  protected readonly outcomes = OUTCOMES;
  protected readonly formatDateTime = formatDateTime;
}
