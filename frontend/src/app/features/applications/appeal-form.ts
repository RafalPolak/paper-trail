import { Component, inject, input, output, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { Api } from '../../api/api';
import { fileAppeal } from '../../api/functions';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';

const LIMIT = 4000;

/** Lets applicants object to a rejection. */
@Component({
  selector: 'pt-appeal-form',
  imports: [
    ErrorNotice,
    MatButton,
    MatError,
    MatFormField,
    MatInput,
    MatLabel,
    ReactiveFormsModule,
  ],
  template: `
    <p>
      You can appeal once, until {{ formatDateTime(until()) }}. Three people who had nothing to do
      with the decision then look at your project.
    </p>
    <form [formGroup]="form" (ngSubmit)="send()">
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label>Why is the decision wrong?</mat-label>
        <textarea
          matInput
          formControlName="grounds"
          rows="5"
          required
          [attr.maxlength]="limit"
        ></textarea>
        <mat-error>Write at least 20 characters.</mat-error>
      </mat-form-field>
      @if (error(); as problem) {
        <pt-error-notice [error]="problem" />
      }
      <button matButton="filled" type="submit" [disabled]="busy()">Send appeal</button>
    </form>
  `,
  styles: `
    p {
      margin: 0 0 1rem;
      max-width: 65ch;
    }

    form {
      display: grid;
      gap: 1rem;
      justify-items: start;
    }

    mat-form-field,
    pt-error-notice {
      width: 100%;
    }
  `,
})
export class AppealForm {
  readonly applicationId = input.required<string>();
  readonly until = input.required<string>();
  readonly sent = output();

  private readonly api = inject(Api);

  protected readonly form = inject(NonNullableFormBuilder).group({
    grounds: ['', [Validators.required, Validators.minLength(20), Validators.maxLength(LIMIT)]],
  });
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);
  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  protected async send(): Promise<void> {
    if (this.form.invalid || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(undefined);
    try {
      await this.api.invoke(fileAppeal, {
        applicationId: this.applicationId(),
        body: { grounds: this.form.getRawValue().grounds.trim() },
      });
      this.sent.emit();
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}
