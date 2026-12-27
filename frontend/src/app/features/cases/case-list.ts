import { booleanAttribute, Component, inject, input, resource } from '@angular/core';
import { MatTabLink, MatTabNav, MatTabNavPanel } from '@angular/material/tabs';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listCases } from '../../api/functions';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';
import { PERMIT_LABELS, STATUS_LABELS } from '../../shared/permit-labels';
import { StatusChip } from '../../shared/status-chip';

const PAGE_SIZE = 100;

/** All applications, for staff. Open and closed ones have a tab each. */
@Component({
  selector: 'pt-case-list',
  imports: [ErrorNotice, MatTabLink, MatTabNav, MatTabNavPanel, RouterLink, StatusChip],
  templateUrl: './case-list.html',
  styleUrl: '../../shared/case-list.scss',
})
export class CaseList {
  private readonly api = inject(Api);

  /** From the address, so that a reload or the back button keeps the tab. */
  readonly closed = input(false, { transform: booleanAttribute });

  protected readonly cases = resource({
    params: () => ({ open: !this.closed(), size: PAGE_SIZE }),
    loader: ({ params }) => this.api.invoke(listCases, params),
  });
  protected readonly permitLabels = PERMIT_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly formatDateTime = formatDateTime;
}
