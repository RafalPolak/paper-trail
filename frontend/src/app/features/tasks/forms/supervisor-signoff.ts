import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { AttachedCaseFile } from '../../../shared/case-file';
import { ProjectFacts } from '../../../shared/project-facts';
import { requireWhile } from '../require-while';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

/** P5: a supervisor signs the approval of a risky project, or refuses to. */
@Component({
  selector: 'pt-supervisor-signoff',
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
  templateUrl: './supervisor-signoff.html',
  styleUrl: './task-form.scss',
})
export class SupervisorSignoff {
  protected readonly work = inject(TaskWork);
  protected readonly approval = this.work.contextOf('pt:supervisor-signoff');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    verdict: this.builder.control<'sign' | 'refuse' | null>(null, Validators.required),
    reason: ['', [Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;

  constructor() {
    requireWhile(this.form.controls.reason, this.form.controls.verdict, 'refuse');
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { verdict, reason } = this.form.getRawValue();
    if (this.form.valid) {
      const approved = verdict === 'sign';
      void this.work.complete(
        {
          formKey: 'pt:supervisor-signoff',
          approved,
          reason: approved ? undefined : reason.trim(),
        },
        approved
          ? 'Signed. We are sending the permit.'
          : 'Rejected. We are emailing your reason to the applicant.',
      );
    }
  }
}
