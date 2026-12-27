import { Component, computed, DestroyRef, inject, input, resource } from '@angular/core';
import { MatTabLink, MatTabNav, MatTabNavPanel } from '@angular/material/tabs';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listTasks } from '../../api/functions';
import { TaskScope } from '../../api/models';
import { formatDateTime } from '../../shared/dates';
import { Deadline } from '../../shared/deadline';
import { ErrorNotice } from '../../shared/error-notice';
import { StatusChip } from '../../shared/status-chip';

const REFRESH = 15_000;
const PAGE_SIZE = 100;

/**
 * The tasks of the signed-in user and of their groups, the most urgent first. Refreshes by
 * itself.
 */
@Component({
  selector: 'pt-inbox',
  imports: [Deadline, ErrorNotice, MatTabLink, MatTabNav, MatTabNavPanel, RouterLink, StatusChip],
  templateUrl: './inbox.html',
  styleUrl: './inbox.scss',
})
export class Inbox {
  private readonly api = inject(Api);

  /** From the address, so that a reload or the back button keeps the tab. */
  readonly tab = input<string>();

  protected readonly scope = computed<TaskScope>(() =>
    this.tab() === 'group' ? 'GROUPS' : 'MINE',
  );

  /** Loads both tabs, because their counters are always visible. */
  protected readonly tasks = resource({
    loader: async () => {
      const [mine, groups] = await Promise.all([this.load('MINE'), this.load('GROUPS')]);
      return { MINE: mine, GROUPS: groups };
    },
  });

  protected readonly formatDateTime = formatDateTime;

  constructor() {
    const timer = setInterval(() => this.tasks.reload(), REFRESH);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  private load(scope: TaskScope) {
    return this.api.invoke(listTasks, { scope, size: PAGE_SIZE });
  }
}
