import { Component, effect, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { ApplicantFacts } from '../../../shared/applicant-facts';
import { FINDING_LABELS } from '../../../shared/applicant-labels';
import { TaskWork } from '../task-work';

const LIMIT = 1000;

@Component({
  selector: 'pt-verify-identity',
  imports: [
    ApplicantFacts,
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatRadioButton,
    MatRadioGroup,
    ReactiveFormsModule,
  ],
  templateUrl: './verify-identity.html',
  styleUrl: './verify-identity.scss',
})
export class VerifyIdentity {
  protected readonly work = inject(TaskWork);
  protected readonly applicant = this.work.contextOf('pt:verify-identity');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    decision: this.builder.control<'confirm' | 'reject' | null>(null, Validators.required),
    reason: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly findingLabels = FINDING_LABELS;

  constructor() {
    effect(() => {
      if (this.work.mine() && !this.work.busy()) {
        this.form.enable();
      } else {
        this.form.disable();
      }
    });
  }

  protected save(): void {
    const { decision, reason } = this.form.getRawValue();
    if (decision === 'confirm') {
      void this.work.complete(
        { formKey: 'pt:verify-identity', verified: true },
        'Identity confirmed. The applicant is verified.',
      );
    } else if (decision === 'reject' && this.form.valid) {
      void this.work.complete(
        { formKey: 'pt:verify-identity', verified: false, reason: reason.trim() },
        'Decision saved. We are emailing the reason to the applicant.',
      );
    }
  }
}
