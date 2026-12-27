import { NgComponentOutlet } from '@angular/common';
import { Component, effect, inject, input, resource } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { Deadline } from '../../shared/deadline';
import { ErrorNotice } from '../../shared/error-notice';
import { TASK_FORMS } from './task-forms';
import { TaskWork } from './task-work';

/** One task: its header, and below it the form that belongs to its form key. */
@Component({
  selector: 'pt-task-page',
  imports: [Deadline, ErrorNotice, MatButton, NgComponentOutlet, RouterLink],
  providers: [TaskWork],
  templateUrl: './task-page.html',
  styleUrl: './task-page.scss',
})
export class TaskPage {
  /** From the address. */
  readonly taskId = input.required<string>();

  protected readonly work = inject(TaskWork);

  protected readonly form = resource({
    params: () =>
      this.work.details.hasValue() ? this.work.details.value().context.formKey : undefined,
    loader: ({ params }) => TASK_FORMS[params](),
  });

  constructor() {
    effect(() => this.work.taskId.set(this.taskId()));
  }
}
