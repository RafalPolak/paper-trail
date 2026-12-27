import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { AttachedCaseFile } from '../../../shared/case-file';
import { formatDateTime } from '../../../shared/dates';
import { STATUS_LABELS } from '../../../shared/permit-labels';
import { ProjectFacts } from '../../../shared/project-facts';
import { TaskWork } from '../task-work';

const LIMIT = 1000;

/** P5: a supervisor explains why a case takes so long. */
@Component({
  selector: 'pt-review-overdue-case',
  imports: [
    AttachedCaseFile,
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    ProjectFacts,
    ReactiveFormsModule,
  ],
  templateUrl: './review-overdue-case.html',
  styleUrl: './task-form.scss',
})
export class ReviewOverdueCase {
  protected readonly work = inject(TaskWork);
  protected readonly overdue = this.work.contextOf('pt:review-overdue-case');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    note: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { note } = this.form.getRawValue();
    if (this.form.valid) {
      void this.work.complete(
        { formKey: 'pt:review-overdue-case', note: note.trim() },
        'Note saved. It is now part of the case file.',
      );
    }
  }
}
