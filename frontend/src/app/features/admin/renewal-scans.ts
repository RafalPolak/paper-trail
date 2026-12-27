import { Component, DestroyRef, inject, resource, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { Api } from '../../api/api';
import { listRenewalScans, startRenewalScan } from '../../api/functions';
import { RenewalScan } from '../../api/models';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';
import { StatusChip } from '../../shared/status-chip';

const REFRESH = 5_000;

/** Starts a search for expiring permits, and shows what came out of the latest ones. */
@Component({
  selector: 'pt-renewal-scans',
  imports: [ErrorNotice, MatButton, StatusChip],
  templateUrl: './renewal-scans.html',
  styleUrl: '../../shared/case-list.scss',
})
export class RenewalScans {
  private readonly api = inject(Api);

  protected readonly scans = resource({ loader: () => this.api.invoke(listRenewalScans) });
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    // Emails go out in the background, so the numbers change without anybody clicking.
    const timer = setInterval(() => this.scans.reload(), REFRESH);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  protected async start(): Promise<void> {
    this.busy.set(true);
    this.error.set(undefined);
    try {
      await this.api.invoke(startRenewalScan);
      this.scans.reload();
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }

  protected describe({ found, finishedAt, emailed, reached, notReached }: RenewalScan): string {
    if (found === 0) {
      return 'Nobody had to be reminded.';
    }
    const permits = found === 1 ? '1 permit expires soon.' : `${found} permits expire soon.`;
    if (!finishedAt) {
      return `${permits} We are still informing the holders.`;
    }
    const results = [
      `${emailed} by email`,
      ...(reached ? [`${reached} reached by a clerk`] : []),
      ...(notReached ? [`${notReached} not reached`] : []),
    ];
    return `${permits} Holders informed: ${results.join(', ')}.`;
  }
}
