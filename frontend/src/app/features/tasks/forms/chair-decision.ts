import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { AppealVote } from '../../../api/models';
import { AttachedCaseFile } from '../../../shared/case-file';
import { VOTE_LABELS } from '../../../shared/permit-labels';
import { ProjectFacts } from '../../../shared/project-facts';
import { VoteList } from '../../../shared/vote-list';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

/** P6: the chair decides about an appeal, because the panel took too long. */
@Component({
  selector: 'pt-chair-decision',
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
    VoteList,
  ],
  templateUrl: './chair-decision.html',
  styleUrl: './task-form.scss',
})
export class ChairDecision {
  protected readonly work = inject(TaskWork);
  protected readonly appeal = this.work.contextOf('pt:chair-decision');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    vote: this.builder.control<AppealVote | null>(null, Validators.required),
    reason: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly choices = Object.entries(VOTE_LABELS);

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { vote, reason } = this.form.getRawValue();
    if (this.form.valid && vote) {
      void this.work.complete(
        { formKey: 'pt:chair-decision', vote, reason: reason.trim() },
        'Decision saved. We are informing the applicant.',
      );
    }
  }
}
