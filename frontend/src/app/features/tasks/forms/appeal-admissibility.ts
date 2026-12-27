import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { AttachedCaseFile } from '../../../shared/case-file';
import { formatDateTime } from '../../../shared/dates';
import { ProjectFacts } from '../../../shared/project-facts';
import { requireWhile } from '../require-while';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

/** P6: a clerk decides whether a panel looks at an appeal. */
@Component({
  selector: 'pt-appeal-admissibility',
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
  templateUrl: './appeal-admissibility.html',
  styleUrl: './task-form.scss',
})
export class AppealAdmissibility {
  protected readonly work = inject(TaskWork);
  protected readonly appeal = this.work.contextOf('pt:appeal-admissibility');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    verdict: this.builder.control<'admit' | 'refuse' | null>(null, Validators.required),
    reason: ['', [Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    requireWhile(this.form.controls.reason, this.form.controls.verdict, 'refuse');
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { verdict, reason } = this.form.getRawValue();
    if (this.form.valid) {
      const admissible = verdict === 'admit';
      void this.work.complete(
        {
          formKey: 'pt:appeal-admissibility',
          admissible,
          reason: admissible ? undefined : reason.trim(),
        },
        admissible
          ? 'Appeal admitted. The panel can vote now.'
          : 'Appeal refused. We are emailing the reason to the applicant.',
      );
    }
  }
}
