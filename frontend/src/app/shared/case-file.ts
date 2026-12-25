import { Component, inject, input, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../api/api';
import { getCase, getDocuments, listReviews, listVisits } from '../api/functions';
import {
  CaseDetails,
  CaseNoteKind,
  DepartmentalReview,
  DocumentFolder,
  SiteVisit,
} from '../api/models';
import { formatDateTime } from './dates';
import { ErrorNotice } from './error-notice';
import { DEPARTMENT_LABELS, PERMIT_DOCUMENT_LABELS } from './permit-labels';
import { StatusChip } from './status-chip';
import { StoredFile } from './stored-file';
import { VisitList } from './visit-list';

/** Everything staff collected about an application. */
export interface CaseFileData {
  details: CaseDetails;
  folder: DocumentFolder;
  reviews: DepartmentalReview[];
  visits: SiteVisit[];
}

export async function loadCaseFile(api: Api, applicationId: string): Promise<CaseFileData> {
  const [details, folder, reviews, visits] = await Promise.all([
    api.invoke(getCase, { applicationId }),
    api.invoke(getDocuments, { applicationId }),
    api.invoke(listReviews, { applicationId }),
    api.invoke(listVisits, { applicationId }),
  ]);
  return { details, folder, reviews, visits };
}

const NOTE_LABELS: Record<CaseNoteKind, string> = {
  OVERDUE_CASE: 'This case takes too long',
  MORATORIUM_AFFECTED: 'A moratorium affects this case',
  MORATORIUM_NOT_AFFECTED: 'A moratorium does not affect this case',
};

/** Documents, reviews, visits and notes, for reading. */
@Component({
  selector: 'pt-case-file',
  imports: [StatusChip, StoredFile, VisitList],
  templateUrl: './case-file.html',
  styleUrl: './case-file.scss',
})
export class CaseFile {
  readonly file = input.required<CaseFileData>();

  protected readonly documentLabels = PERMIT_DOCUMENT_LABELS;
  protected readonly departmentLabels = DEPARTMENT_LABELS;
  protected readonly noteLabels = NOTE_LABELS;
  protected readonly formatDateTime = formatDateTime;
}

/** The case file next to a task. */
@Component({
  selector: 'pt-attached-case-file',
  imports: [CaseFile, ErrorNotice, RouterLink],
  template: `
    @if (file.hasValue()) {
      <pt-case-file [file]="file.value()" />
      <p><a [routerLink]="['/cases', applicationId()]">Open the whole case</a></p>
    } @else if (file.error()) {
      <pt-error-notice [error]="file.error()" retryLabel="Try again" (retry)="file.reload()" />
    } @else {
      <p role="status">Loading the case file</p>
    }
  `,
})
export class AttachedCaseFile {
  readonly applicationId = input.required<string>();

  private readonly api = inject(Api);

  protected readonly file = resource({
    params: () => this.applicationId(),
    loader: ({ params }) => loadCaseFile(this.api, params),
  });
}
