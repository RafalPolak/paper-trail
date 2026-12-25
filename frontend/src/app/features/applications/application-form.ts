import { Component, effect, inject, input, resource, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatOption, MatSelect } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { createApplication, getApplication, updateApplication } from '../../api/functions';
import { ApplicationData, PermitType, Region } from '../../api/models';
import { ErrorNotice } from '../../shared/error-notice';
import { PERMIT_LABELS, REGION_LABELS } from '../../shared/permit-labels';

/** Starts a new draft, or changes an existing one. */
@Component({
  selector: 'pt-application-form',
  imports: [
    ErrorNotice,
    MatButton,
    MatCheckbox,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatOption,
    MatSelect,
    ReactiveFormsModule,
    RouterLink,
  ],
  templateUrl: './application-form.html',
  styleUrl: './application-form.scss',
})
export class ApplicationForm {
  /** From the address. Missing for a new application. */
  readonly applicationId = input<string>();

  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly builder = inject(NonNullableFormBuilder);

  protected readonly form = this.builder.group({
    permitType: this.builder.control<PermitType>('RENOVATION'),
    siteAddress: ['', [Validators.required, Validators.minLength(5), Validators.maxLength(200)]],
    region: this.builder.control<Region>('NORTH'),
    description: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(4000)]],
    estimatedCost: this.builder.control<number | null>(null, [
      Validators.required,
      Validators.min(1),
      Validators.max(1_000_000_000),
      Validators.pattern(/^\d+$/),
    ]),
    heritageZone: false,
    floodZone: false,
  });

  protected readonly existing = resource({
    params: () => this.applicationId(),
    loader: ({ params }) => this.api.invoke(getApplication, { applicationId: params }),
  });

  protected readonly permitTypes = Object.entries(PERMIT_LABELS);
  protected readonly regions = Object.entries(REGION_LABELS);
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);

  constructor() {
    effect(() => {
      if (this.existing.hasValue()) {
        this.form.setValue(this.existing.value().data);
      }
    });
  }

  protected async save(): Promise<void> {
    if (this.form.invalid || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(undefined);
    try {
      const body = this.form.getRawValue() as ApplicationData;
      const applicationId = this.applicationId();
      const { id } = applicationId
        ? await this.api.invoke(updateApplication, { applicationId, body })
        : await this.api.invoke(createApplication, { body });
      await this.router.navigate(['/applications', id]);
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}
