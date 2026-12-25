import { Component, computed, input } from '@angular/core';
import { ApplicationData, RiskLevel } from '../api/models';
import { Facts } from './facts';
import { formatEuros } from './money';
import { PERMIT_LABELS, REGION_LABELS, RISK_LABELS } from './permit-labels';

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
  readonly fee = input<number>();
  readonly riskLevel = input<RiskLevel>();

  protected readonly facts = computed(() => {
    const data = this.data();
    const applicantName = this.applicantName();
    const fee = this.fee();
    const riskLevel = this.riskLevel();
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
      { label: 'Estimated cost', value: formatEuros(data.estimatedCost) },
      ...(zones.length > 0 ? [{ label: 'Special zones', value: zones.join(', ') }] : []),
      ...(riskLevel ? [{ label: 'Risk', value: RISK_LABELS[riskLevel] }] : []),
      ...(fee ? [{ label: 'Fee', value: formatEuros(fee) }] : []),
    ];
  });
}
