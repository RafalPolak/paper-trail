import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { submitEnquiry } from '../../api/functions';
import { ErrorNotice } from '../../shared/error-notice';

/** The form for a new question. */
@Component({
  selector: 'pt-new-enquiry',
  imports: [
    ErrorNotice,
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    ReactiveFormsModule,
    RouterLink,
  ],
  templateUrl: './new-enquiry.html',
  styleUrl: './new-enquiry.scss',
})
export class NewEnquiry {
  private readonly api = inject(Api);
  private readonly router = inject(Router);

  protected readonly form = inject(NonNullableFormBuilder).group({
    subject: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(120)]],
    question: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(4000)]],
  });
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);

  protected async send(): Promise<void> {
    if (this.form.invalid || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(undefined);
    try {
      const enquiry = await this.api.invoke(submitEnquiry, { body: this.form.getRawValue() });
      await this.router.navigate(['/enquiries', enquiry.id]);
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}
