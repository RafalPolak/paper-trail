import { Component, DestroyRef, inject, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listIncidents, listProcesses } from '../../api/functions';
import { ErrorNotice } from '../../shared/error-notice';
import { StatusChip } from '../../shared/status-chip';
import { IncidentList } from './incident-list';

const REFRESH = 15_000;

/** What the system is doing, and what is stuck. */
@Component({
  selector: 'pt-process-list',
  imports: [ErrorNotice, IncidentList, RouterLink, StatusChip],
  templateUrl: './process-list.html',
  styleUrl: './process-list.scss',
})
export class ProcessList {
  private readonly api = inject(Api);

  protected readonly overview = resource({
    loader: async () => {
      const [processes, incidents] = await Promise.all([
        this.api.invoke(listProcesses),
        this.api.invoke(listIncidents),
      ]);
      return { processes, incidents };
    },
  });

  constructor() {
    const timer = setInterval(() => this.overview.reload(), REFRESH);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }
}
