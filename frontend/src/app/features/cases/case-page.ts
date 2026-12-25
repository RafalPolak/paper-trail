import { Component, computed, inject, input, linkedSignal, resource } from '@angular/core';
import { MatButtonToggle, MatButtonToggleGroup } from '@angular/material/button-toggle';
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
import { ProcessMap } from './process-map';

@Component({
  selector: 'pt-case-page',
  imports: [
    CaseFile,
    ErrorNotice,
    MatButtonToggle,
    MatButtonToggleGroup,
    ProcessMap,
    ProjectFacts,
    RouterLink,
    StatusChip,
    Trail,
  ],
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

  /** Starts with the process where something happens right now, which is the last one that still runs. */
  protected readonly shown = linkedSignal(() => {
    const views = this.processes.value() ?? [];
    return (views.filter((view) => view.activeSteps.length > 0).at(-1) ?? views[0])?.name;
  });
  protected readonly view = computed(() =>
    this.processes.value()?.find((view) => view.name === this.shown()),
  );

  protected readonly permitLabels = PERMIT_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly formatDate = formatDate;
  protected readonly formatDateTime = formatDateTime;
}
