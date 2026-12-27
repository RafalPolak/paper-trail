import { Component, inject, resource } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listMyApplications } from '../../api/functions';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';
import { PERMIT_LABELS, STATUS_LABELS } from '../../shared/permit-labels';
import { StatusChip } from '../../shared/status-chip';

/** The applicant's own applications. */
@Component({
  selector: 'pt-application-list',
  imports: [ErrorNotice, MatButton, RouterLink, StatusChip],
  templateUrl: './application-list.html',
  styleUrl: '../../shared/case-list.scss',
})
export class ApplicationList {
  private readonly api = inject(Api);

  protected readonly applications = resource({
    loader: () => this.api.invoke(listMyApplications),
  });
  protected readonly permitLabels = PERMIT_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly formatDateTime = formatDateTime;
}
