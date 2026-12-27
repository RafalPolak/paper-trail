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

/** P5: a case officer approves or rejects an application. */
@Component({
  selector: 'pt-decide-application',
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
  templateUrl: './decide-application.html',
  styleUrl: './task-form.scss',
})
export class DecideApplication {
  protected readonly work = inject(TaskWork);
  protected readonly decision = this.work.contextOf('pt:decide-application');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    verdict: this.builder.control<'approve' | 'reject' | null>(null, Validators.required),
    reason: ['', [Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;

  constructor() {
    requireWhile(this.form.controls.reason, this.form.controls.verdict, 'reject');
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { verdict, reason } = this.form.getRawValue();
    if (this.form.valid) {
      const approved = verdict === 'approve';
      void this.work.complete(
        { formKey: 'pt:decide-application', approved, reason: reason.trim() || undefined },
        this.confirmation(approved),
      );
    }
  }

  private confirmation(approved: boolean): string {
    if (approved && this.decision()?.approvalNeedsSignature) {
      return 'Decision saved. A supervisor has to sign it.';
    }
    return approved
      ? 'Approved. We are sending the permit.'
      : 'Rejected. We are emailing the reason to the applicant.';
  }
}
