import { Component, effect, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatOption, MatSelect } from '@angular/material/select';
import { ApplicantDetails, DocumentType } from '../../api/models';
import { DOCUMENT_LABELS } from '../../shared/applicant-labels';

const text = (min: number, max: number) => [
  Validators.required,
  Validators.minLength(min),
  Validators.maxLength(max),
];

/** The personal details of an applicant, to fill in or to correct. */
@Component({
  selector: 'pt-profile-form',
  imports: [
    MatButton,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatOption,
    MatSelect,
    ReactiveFormsModule,
  ],
  templateUrl: './profile-form.html',
  styleUrl: './profile-form.scss',
})
export class ProfileForm {
  /** Details from an earlier attempt, to correct instead of typing everything again. */
  readonly details = input<ApplicantDetails>();
  readonly busy = input(false);
  readonly submitted = output<ApplicantDetails>();

  private readonly builder = inject(NonNullableFormBuilder);
  protected readonly form = this.builder.group({
    fullName: ['', text(3, 120)],
    dateOfBirth: ['', Validators.required],
    street: ['', text(3, 120)],
    postalCode: ['', text(2, 12)],
    city: ['', text(2, 80)],
    documentType: this.builder.control<DocumentType>('IDENTITY_CARD'),
    documentNumber: ['', [...text(5, 30), Validators.pattern(/^[A-Za-z0-9 -]+$/)]],
  });

  protected readonly today = new Date().toISOString().slice(0, 10);
  protected readonly documentTypes = Object.entries(DOCUMENT_LABELS);

  constructor() {
    effect(() => {
      const details = this.details();
      if (details) {
        this.form.setValue(details);
      }
    });
  }

  protected send(): void {
    if (this.form.valid) {
      this.submitted.emit(this.form.getRawValue());
    }
  }
}
