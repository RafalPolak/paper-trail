import { Component, inject, input, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { getMonitoredCase, listIncidents } from '../../api/functions';
import { ErrorNotice } from '../../shared/error-notice';
import { ProcessMaps } from '../cases/process-maps';
import { IncidentList } from './incident-list';

/** The diagrams of any case, and what is stuck in it. Shows nothing personal. */
@Component({
  selector: 'pt-monitored-case',
  imports: [ErrorNotice, IncidentList, ProcessMaps, RouterLink],
  template: `
    <p><a routerLink="/admin/processes">Back to all processes</a></p>

    @if (page.hasValue()) {
      <h1>{{ page.value().caseName ?? 'Case' }}</h1>
      @if (page.value().incidents.length > 0) {
        <pt-incident-list
          [incidents]="page.value().incidents"
          [linked]="false"
          (retried)="page.reload()"
        />
      }
      @if (page.value().processes.length > 0) {
        <pt-process-maps [views]="page.value().processes" />
      } @else {
        <p>There are no processes behind this case.</p>
      }
    } @else if (page.error()) {
      <pt-error-notice [error]="page.error()" retryLabel="Try again" (retry)="page.reload()" />
    } @else {
      <div class="skeleton" role="status" aria-label="Loading the case"></div>
    }
  `,
  styles: `
    pt-incident-list {
      display: block;
      margin-bottom: 1.5rem;
    }

    .skeleton {
      height: 28rem;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--mat-sys-surface-container);
    }
  `,
})
export class MonitoredCase {
  /** From the address. */
  readonly businessKey = input.required<string>();

  private readonly api = inject(Api);

  protected readonly page = resource({
    params: () => this.businessKey(),
    loader: async ({ params: businessKey }) => {
      const [monitored, incidents] = await Promise.all([
        this.api.invoke(getMonitoredCase, { businessKey }),
        this.api.invoke(listIncidents),
      ]);
      return {
        ...monitored,
        incidents: incidents.filter((incident) => incident.businessKey === businessKey),
      };
    },
  });
}
