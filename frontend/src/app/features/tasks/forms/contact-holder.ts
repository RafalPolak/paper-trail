import { Component, computed, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatRadioButton, MatRadioGroup } from '@angular/material/radio';
import { RouterLink } from '@angular/router';
import { formatDate } from '../../../shared/dates';
import { Facts } from '../../../shared/facts';
import { TaskWork } from '../task-work';

const LIMIT = 1000;

/** P7: a clerk contacts a permit holder whose email address does not work. */
@Component({
  selector: 'pt-contact-holder',
  imports: [
    Facts,
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatRadioButton,
    MatRadioGroup,
    ReactiveFormsModule,
    RouterLink,
  ],
  templateUrl: './contact-holder.html',
  styleUrl: './task-form.scss',
})
export class ContactHolder {
  protected readonly work = inject(TaskWork);
  protected readonly holder = this.work.contextOf('pt:contact-holder');

  protected readonly facts = computed(() => {
    const holder = this.holder();
    return holder
      ? [
          { label: 'Permit holder', value: holder.holderName },
          { label: 'Permit', value: holder.permitNumber },
          { label: 'Site', value: holder.siteAddress },
          { label: 'Valid until', value: formatDate(holder.expiresOn) },
          { label: 'Wrong email address', value: holder.failedEmail },
          { label: 'Postal address', value: holder.postalAddress ?? 'Unknown' },
        ]
      : [];
  });

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    result: this.builder.control<'reached' | 'not-reached' | null>(null, Validators.required),
    note: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(LIMIT)]],
  });

  protected readonly limit = LIMIT;

  constructor() {
    this.work.lockUntilClaimed(this.form);
  }

  protected save(): void {
    const { result, note } = this.form.getRawValue();
    if (this.form.valid) {
      void this.work.complete(
        { formKey: 'pt:contact-holder', reached: result === 'reached', note: note.trim() },
        'Result saved.',
      );
    }
  }
}
