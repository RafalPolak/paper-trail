import { Component, computed, input } from '@angular/core';
import { ApplicantDetails } from '../api/models';
import { DOCUMENT_LABELS } from './applicant-labels';
import { formatDate } from './dates';
import { Facts } from './facts';

/** The personal details of an applicant, for reading. */
@Component({
  selector: 'pt-applicant-facts',
  imports: [Facts],
  template: `<pt-facts [facts]="facts()" />`,
})
export class ApplicantFacts {
  readonly details = input.required<ApplicantDetails>();
  /** Shown right below the name, so that the two are easy to compare. */
  readonly accountName = input<string>();

  protected readonly facts = computed(() => {
    const details = this.details();
    const accountName = this.accountName();
    return [
      { label: 'Full name', value: details.fullName },
      ...(accountName ? [{ label: 'Name in account', value: accountName }] : []),
      { label: 'Date of birth', value: formatDate(details.dateOfBirth) },
      { label: 'Address', value: `${details.street}, ${details.postalCode} ${details.city}` },
      { label: DOCUMENT_LABELS[details.documentType], value: details.documentNumber },
    ];
  });
}
