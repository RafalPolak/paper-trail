import { Component, computed, inject, input, resource, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import {
  completeRemediation,
  getApplication,
  getDocuments,
  getMyProfile,
  listVisits,
  resubmitDocuments,
  submitApplication,
} from '../../api/functions';
import { ErrorNotice } from '../../shared/error-notice';
import { PERMIT_LABELS, STATUS_LABELS } from '../../shared/permit-labels';
import { ProjectFacts } from '../../shared/project-facts';
import { StateNotice } from '../../shared/state-notice';
import { StatusChip } from '../../shared/status-chip';
import { Trail } from '../../shared/trail';
import { VisitList } from '../../shared/visit-list';
import { DocumentUpload } from './document-upload';

@Component({
  selector: 'pt-application-page',
  imports: [
    DocumentUpload,
    ErrorNotice,
    MatButton,
    ProjectFacts,
    RouterLink,
    StateNotice,
    StatusChip,
    Trail,
    VisitList,
  ],
  templateUrl: './application-page.html',
  styleUrl: './application-page.scss',
})
export class ApplicationPage {
  /** From the address. */
  readonly applicationId = input.required<string>();

  private readonly api = inject(Api);

  protected readonly page = resource({
    params: () => this.applicationId(),
    loader: async ({ params: applicationId }) => {
      const [details, folder, visits] = await Promise.all([
        this.api.invoke(getApplication, { applicationId }),
        this.api.invoke(getDocuments, { applicationId }),
        this.api.invoke(listVisits, { applicationId }),
      ]);
      // Only drafts need to know whether the applicant may submit them.
      const verified =
        details.application.status !== 'DRAFT' ||
        (await this.api.invoke(getMyProfile)).status === 'VERIFIED';
      return { ...details, folder, visits, verified };
    },
  });

  protected readonly missing = computed(
    () => this.page.value()?.folder.slots.filter((slot) => slot.needed).length ?? 0,
  );
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);
  protected readonly permitLabels = PERMIT_LABELS;
  protected readonly statusLabels = STATUS_LABELS;

  protected submit(): Promise<void> {
    return this.run(() =>
      this.api.invoke(submitApplication, { applicationId: this.applicationId() }),
    );
  }

  protected resubmit(): Promise<void> {
    return this.run(() =>
      this.api.invoke(resubmitDocuments, { applicationId: this.applicationId() }),
    );
  }

  protected reportRepairs(): Promise<void> {
    return this.run(() =>
      this.api.invoke(completeRemediation, { applicationId: this.applicationId() }),
    );
  }

  private async run(action: () => Promise<unknown>): Promise<void> {
    this.busy.set(true);
    this.error.set(undefined);
    try {
      await action();
      this.page.reload();
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}
