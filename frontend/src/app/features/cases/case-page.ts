import { Component, inject, input, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listCaseProcesses } from '../../api/functions';
import { CaseFile, loadCaseFile } from '../../shared/case-file';
import { formatDate, formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';
import { PERMIT_LABELS, STATUS_LABELS } from '../../shared/permit-labels';
import { ProjectFacts } from '../../shared/project-facts';
import { StatusChip } from '../../shared/status-chip';
import { Trail } from '../../shared/trail';
import { ProcessMaps } from './process-maps';

/** Everything staff may know about an application, with the live diagrams of its processes. */
@Component({
  selector: 'pt-case-page',
  imports: [CaseFile, ErrorNotice, ProcessMaps, ProjectFacts, RouterLink, StatusChip, Trail],
  templateUrl: './case-page.html',
  styleUrl: './case-page.scss',
})
export class CasePage {
  /** From the address. */
  readonly applicationId = input.required<string>();

  private readonly api = inject(Api);

  protected readonly file = resource({
    params: () => this.applicationId(),
    loader: ({ params }) => loadCaseFile(this.api, params),
  });
  protected readonly processes = resource({
    params: () => this.applicationId(),
    loader: ({ params }) => this.api.invoke(listCaseProcesses, { applicationId: params }),
  });

  protected readonly permitLabels = PERMIT_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly formatDate = formatDate;
  protected readonly formatDateTime = formatDateTime;
}
