import { Component, computed, input } from '@angular/core';
import { ApplicationData } from '../api/models';
import { Facts } from './facts';
import { PERMIT_LABELS, REGION_LABELS } from './permit-labels';

const EUROS = new Intl.NumberFormat('en-GB', {
  style: 'currency',
  currency: 'EUR',
  maximumFractionDigits: 0,
});

/** What someone wants to build, for reading. */
@Component({
  selector: 'pt-project-facts',
  imports: [Facts],
  template: `<pt-facts [facts]="facts()" />`,
})
export class ProjectFacts {
  readonly data = input.required<ApplicationData>();
  /** Leave it out where the applicant reads their own application. */
  readonly applicantName = input<string>();

  protected readonly facts = computed(() => {
    const data = this.data();
    const applicantName = this.applicantName();
    const zones = [
      ...(data.heritageZone ? ['heritage zone'] : []),
      ...(data.floodZone ? ['flood zone'] : []),
    ];
    return [
      ...(applicantName ? [{ label: 'Applicant', value: applicantName }] : []),
      { label: 'Project', value: PERMIT_LABELS[data.permitType] },
      { label: 'Address', value: data.siteAddress },
      { label: 'Region', value: REGION_LABELS[data.region] },
      { label: 'Description', value: data.description },
      { label: 'Estimated cost', value: EUROS.format(data.estimatedCost) },
      ...(zones.length > 0 ? [{ label: 'Special zones', value: zones.join(', ') }] : []),
    ];
  });
}
