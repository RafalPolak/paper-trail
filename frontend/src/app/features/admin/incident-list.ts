import { Component, inject, input, output, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { retryIncident } from '../../api/functions';
import { Incident } from '../../api/models';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';

/** Steps that failed too often. An administrator can run them again, once the cause is gone. */
@Component({
  selector: 'pt-incident-list',
  imports: [ErrorNotice, MatButton, RouterLink],
  template: `
    @if (error(); as problem) {
      <pt-error-notice [error]="problem" />
    }
    <ul>
      @for (incident of incidents(); track incident.id) {
        <li>
          <div>
            <strong>{{ incident.stepName }}</strong>
            <p>{{ incident.processName }}, {{ formatDateTime(incident.occurredAt) }}</p>
            @if (linked() && incident.businessKey; as businessKey) {
              <p>
                <a [routerLink]="['/admin/cases', businessKey]">{{
                  incident.caseName ?? 'Open the case'
                }}</a>
              </p>
            }
            <p class="message">{{ incident.message }}</p>
          </div>
          <button
            matButton="outlined"
            type="button"
            [disabled]="busy()"
            [attr.aria-label]="'Run again: ' + incident.stepName + ' ' + (incident.caseName ?? '')"
            (click)="retry(incident.id)"
          >
            Run again
          </button>
        </li>
      }
    </ul>
  `,
  styles: `
    ul {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    li {
      display: flex;
      flex-wrap: wrap;
      align-items: start;
      justify-content: space-between;
      gap: 0.5rem 1.5rem;
      padding: 1rem;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);

      & + li {
        margin-top: 0.75rem;
      }

      > div {
        flex: 1 1 20rem;
      }
    }

    p {
      margin: 0.25rem 0 0;
    }

    a {
      color: inherit;
    }

    .message {
      font-family: ui-monospace, monospace;
      font-size: 0.875rem;
      overflow-wrap: anywhere;
    }

    button {
      --mat-button-outlined-label-text-color: var(--mat-sys-on-error-container);
      --mat-button-outlined-outline-color: var(--mat-sys-on-error-container);
    }
  `,
})
export class IncidentList {
  readonly incidents = input.required<Incident[]>();
  /** Off on the page of the case itself. */
  readonly linked = input(true);
  readonly retried = output();

  private readonly api = inject(Api);

  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);
  protected readonly formatDateTime = formatDateTime;

  protected async retry(incidentId: string): Promise<void> {
    this.busy.set(true);
    this.error.set(undefined);
    try {
      await this.api.invoke(retryIncident, { incidentId });
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
      // Also after a failure, because a colleague may have been faster.
      this.retried.emit();
    }
  }
}
