import { Component, inject } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { ProjectFacts } from '../../../shared/project-facts';
import { VisitList } from '../../../shared/visit-list';
import { TaskWork } from '../task-work';

function inTheFuture({ value }: AbstractControl<string>): ValidationErrors | null {
  return Date.parse(value) > Date.now() ? null : { past: true };
}

/** P4: an inspector chooses the date of a visit. */
@Component({
  selector: 'pt-schedule-inspection',
  imports: [
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    ProjectFacts,
    ReactiveFormsModule,
    VisitList,
  ],
  templateUrl: './schedule-inspection.html',
  styleUrl: './task-form.scss',
})
export class ScheduleInspection {
  protected readonly work = inject(TaskWork);
  protected readonly inspection = this.work.contextOf('pt:schedule-inspection');

  protected readonly form = inject(NonNullableFormBuilder).group({
    visitAt: ['', [Validators.required, inTheFuture]],
  });

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    if (this.form.valid) {
      // The field has no time zone. Date reads it as local time, which is what the inspector meant.
      const visitAt = new Date(this.form.getRawValue().visitAt).toISOString();
      void this.work.complete(
        { formKey: 'pt:schedule-inspection', visitAt },
        'Visit scheduled. We are telling the applicant.',
      );
    }
  }
}
