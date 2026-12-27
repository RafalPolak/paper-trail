import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { AttachedCaseFile } from '../../../shared/case-file';
import { Recommendation } from '../../../api/models';
import { DEPARTMENT_LABELS } from '../../../shared/permit-labels';
import { ProjectFacts } from '../../../shared/project-facts';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

/** P5: a department gives its view on a project. */
@Component({
  selector: 'pt-departmental-review',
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
  templateUrl: './departmental-review.html',
  styleUrl: './task-form.scss',
})
export class DepartmentalReview {
  protected readonly work = inject(TaskWork);
  protected readonly review = this.work.contextOf('pt:departmental-review');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    comments: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
    recommendation: this.builder.control<Recommendation | null>(null, Validators.required),
  });

  protected readonly limit = LIMIT;
  protected readonly departmentLabels = DEPARTMENT_LABELS;

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { comments, recommendation } = this.form.getRawValue();
    if (this.form.valid && recommendation) {
      void this.work.complete(
        { formKey: 'pt:departmental-review', recommendation, comments: comments.trim() },
        'Review saved. The case officer will read it.',
      );
    }
  }
}
