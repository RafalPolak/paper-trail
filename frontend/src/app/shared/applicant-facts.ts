import { Component, computed, input } from '@angular/core';
import { ApplicantDetails } from '../api/models';
import { DOCUMENT_LABELS } from './applicant-labels';
import { formatDate } from './dates';

/** The personal details of an applicant, for reading. */
@Component({
  selector: 'pt-applicant-facts',
  template: `
    <dl>
      @for (fact of facts(); track fact.label) {
        <dt>{{ fact.label }}</dt>
        <dd>{{ fact.value }}</dd>
      }
    </dl>
  `,
  styles: `
    dl {
      display: grid;
      grid-template-columns: max-content minmax(0, 1fr);
      gap: 0.5rem 1.5rem;
      margin: 0;
    }

    dt {
      color: var(--pt-muted);
    }

    dd {
      margin: 0;
      overflow-wrap: anywhere;
      font-variant-numeric: tabular-nums;
    }
  `,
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
