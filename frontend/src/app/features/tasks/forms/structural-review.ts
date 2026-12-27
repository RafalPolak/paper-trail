import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { formatDateTime } from '../../../shared/dates';
import { ProjectFacts } from '../../../shared/project-facts';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

/** P4: an engineer assesses the structure, and can overrule the inspector. */
@Component({
  selector: 'pt-structural-review',
  imports: [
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
  templateUrl: './structural-review.html',
  styleUrl: './task-form.scss',
})
export class StructuralReview {
  protected readonly work = inject(TaskWork);
  protected readonly inspection = this.work.contextOf('pt:structural-review');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    assessment: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
    verdict: this.builder.control<'safe' | 'unsafe' | null>(null, Validators.required),
  });

  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { assessment, verdict } = this.form.getRawValue();
    if (this.form.valid) {
      void this.work.complete(
        {
          formKey: 'pt:structural-review',
          safe: verdict === 'safe',
          assessment: assessment.trim(),
        },
        'Assessment saved.',
      );
    }
  }
}
