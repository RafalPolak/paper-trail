import { Component, effect, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { formatDateTime } from '../../../shared/dates';
import { TaskWork } from '../task-work';

const LIMIT = 4000;

@Component({
  selector: 'pt-answer-enquiry',
  imports: [MatButton, MatError, MatFormField, MatHint, MatInput, MatLabel, ReactiveFormsModule],
  templateUrl: './answer-enquiry.html',
  styleUrl: './answer-enquiry.scss',
})
export class AnswerEnquiry {
  protected readonly work = inject(TaskWork);
  protected readonly enquiry = this.work.contextOf('pt:answer-enquiry');

  protected readonly form = inject(NonNullableFormBuilder).group({
    answer: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    effect(() => {
      if (this.work.mine() && !this.work.busy()) {
        this.form.enable();
      } else {
        this.form.disable();
      }
    });
  }

  protected send(): void {
    if (this.form.valid) {
      void this.work.complete(
        { formKey: 'pt:answer-enquiry', answer: this.form.getRawValue().answer.trim() },
        'Answer saved. We are emailing it to the applicant.',
      );
    }
  }
}
