import { Component, input } from '@angular/core';
import { InspectionOutcome, SiteVisit } from '../api/models';
import { formatDateTime } from './dates';
import { StatusChip } from './status-chip';
import { Tone } from './tone';

const OUTCOMES: Record<InspectionOutcome, { label: string; tone: Tone }> = {
  PASS: { label: 'All fine', tone: 'good' },
  REMEDIABLE: { label: 'Repairs needed', tone: 'attention' },
  FAIL: { label: 'Not acceptable', tone: 'bad' },
};

/** Planned and past visits to the site, with what was found. */
@Component({
  selector: 'pt-visit-list',
  imports: [StatusChip],
  template: `
    <ol>
      @for (visit of visits(); track visit.number) {
        <li>
          <p class="when">
            <time [attr.datetime]="visit.visitAt">{{ formatDateTime(visit.visitAt) }}</time>
            @if (visit.outcome; as outcome) {
              <pt-status-chip [tone]="outcomes[outcome].tone">
                {{ outcomes[outcome].label }}
              </pt-status-chip>
            } @else {
              <pt-status-chip>Planned</pt-status-chip>
            }
          </p>
          @if (visit.report; as report) {
            <p>{{ report }}</p>
          }
          @if (visit.assessment; as assessment) {
            <p><strong>Engineer:</strong> {{ assessment }}</p>
          }
        </li>
      }
    </ol>
  `,
  styles: `
    ol {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    li {
      padding: 0.75rem 0;
      border-top: 1px solid var(--mat-sys-outline-variant);
    }

    p {
      margin: 0.25rem 0 0;
      max-width: 65ch;
      overflow-wrap: anywhere;
      white-space: pre-line;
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
export class VisitList {
  readonly visits = input.required<SiteVisit[]>();

  protected readonly outcomes = OUTCOMES;
  protected readonly formatDateTime = formatDateTime;
}
