import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { Region } from '../../../api/models';
import { ProjectFacts } from '../../../shared/project-facts';
import { TaskWork } from '../task-work';

/** P4: a supervisor finds another team for an inspection. */
@Component({
  selector: 'pt-reassign-inspection',
  imports: [MatButton, MatRadioButton, MatRadioGroup, ProjectFacts, ReactiveFormsModule],
  templateUrl: './reassign-inspection.html',
  styleUrl: './task-form.scss',
})
export class ReassignInspection {
  protected readonly work = inject(TaskWork);
  protected readonly inspection = this.work.contextOf('pt:reassign-inspection');

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    team: this.builder.control<Region | null>(null, Validators.required),
  });

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { team } = this.form.getRawValue();
    if (team) {
      void this.work.complete(
        { formKey: 'pt:reassign-inspection', team },
        'Inspection reassigned. The team sees it in its inbox.',
      );
    }
  }
}
