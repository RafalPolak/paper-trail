import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { InspectionOutcome } from '../../../api/models';
import { formatDateTime } from '../../../shared/dates';
import { ProjectFacts } from '../../../shared/project-facts';
import { VisitList } from '../../../shared/visit-list';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

/** P4: an inspector writes down what they found. */
@Component({
  selector: 'pt-record-inspection',
  imports: [
    MatButton,
    MatCheckbox,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatRadioButton,
    MatRadioGroup,
    ProjectFacts,
    ReactiveFormsModule,
    VisitList,
  ],
  templateUrl: './record-inspection.html',
  styleUrl: './task-form.scss',
})
export class RecordInspection {
  protected readonly work = inject(TaskWork);
  protected readonly inspection = this.work.contextOf('pt:record-inspection');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    report: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
    structuralConcern: false,
    safetyHazard: false,
    outcome: this.builder.control<InspectionOutcome | null>(null, Validators.required),
  });

  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { outcome, report, ...followUp } = this.form.getRawValue();
    if (this.form.valid && outcome) {
      void this.work.complete(
        { formKey: 'pt:record-inspection', outcome, report: report.trim(), ...followUp },
        'Findings saved.',
      );
    }
  }
}
