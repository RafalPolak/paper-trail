import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { AttachedCaseFile } from '../../../shared/case-file';
import { formatDateTime } from '../../../shared/dates';
import { ProjectFacts } from '../../../shared/project-facts';
import { TaskWork } from '../task-work';

const LIMIT = 1000;

/** P5: a supervisor decides whether a moratorium affects a case. */
@Component({
  selector: 'pt-assess-moratorium',
  imports: [
    AttachedCaseFile,
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatRadioButton,
    MatRadioGroup,
    ProjectFacts,
    ReactiveFormsModule,
  ],
  templateUrl: './assess-moratorium.html',
  styleUrl: './task-form.scss',
})
export class AssessMoratorium {
  protected readonly work = inject(TaskWork);
  protected readonly moratorium = this.work.contextOf('pt:assess-moratorium');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    verdict: this.builder.control<'affected' | 'not-affected' | null>(null, Validators.required),
    note: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { verdict, note } = this.form.getRawValue();
    if (this.form.valid) {
      void this.work.complete(
        { formKey: 'pt:assess-moratorium', affected: verdict === 'affected', note: note.trim() },
        'Assessment saved. It is now part of the case file.',
      );
    }
  }
}
