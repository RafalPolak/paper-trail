import { Component, inject, input, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listProcesses, listProcessInstances } from '../../api/functions';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';
import { StatusChip } from '../../shared/status-chip';

const PAGE_SIZE = 100;

/** What one process is working on. */
@Component({
  selector: 'pt-process-instances',
  imports: [ErrorNotice, RouterLink, StatusChip],
  templateUrl: './process-instances.html',
  styleUrl: '../../shared/case-list.scss',
})
export class ProcessInstances {
  /** From the address. */
  readonly processKey = input.required<string>();

  private readonly api = inject(Api);

  protected readonly page = resource({
    params: () => this.processKey(),
    loader: async ({ params: processKey }) => {
      const [processes, instances] = await Promise.all([
        this.api.invoke(listProcesses),
        this.api.invoke(listProcessInstances, { processKey, size: PAGE_SIZE }),
      ]);
      const name = processes.find(({ key }) => key === processKey)?.name ?? processKey;
      return { name, ...instances };
    },
  });
  protected readonly formatDateTime = formatDateTime;
}
