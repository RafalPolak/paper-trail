import { Component, inject, resource, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Api } from '../../api/api';
import { declareMoratorium, listMoratoriums } from '../../api/functions';
import { ConfirmAction } from '../../shared/confirm-action';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';

const LIMIT = 1000;

/** Announces a moratorium to all open cases at once. */
@Component({
  selector: 'pt-moratoriums',
  imports: [
    ConfirmAction,
    ErrorNotice,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    ReactiveFormsModule,
  ],
  templateUrl: './moratoriums.html',
  styleUrl: './moratoriums.scss',
})
export class Moratoriums {
  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly moratoriums = resource({
    loader: () => this.api.invoke(listMoratoriums),
  });
  protected readonly form = inject(NonNullableFormBuilder).group({
    reason: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);
  protected readonly limit = LIMIT;
  protected readonly formatDateTime = formatDateTime;

  protected async declare(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set(undefined);
    try {
      await this.api.invoke(declareMoratorium, {
        body: { reason: this.form.getRawValue().reason.trim() },
      });
      this.form.reset();
      this.moratoriums.reload();
      this.snackBar.open('Moratorium declared. Supervisors have new tasks.', undefined, {
        duration: 5000,
      });
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}
