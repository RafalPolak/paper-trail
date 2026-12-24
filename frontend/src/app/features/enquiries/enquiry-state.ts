import { Component, input } from '@angular/core';
import { EnquiryStatus } from '../../api/models';

@Component({
  selector: 'pt-enquiry-state',
  template: `{{ status() === 'ANSWERED' ? 'Answered' : 'Waiting for an answer' }}`,
  host: { '[class.answered]': "status() === 'ANSWERED'" },
  styles: `
    :host {
      display: inline-block;
      padding: 0.125rem 0.625rem;
      border-radius: var(--mat-sys-corner-small);
      background: var(--mat-sys-surface-container-high);
      color: var(--pt-muted);
      font: var(--mat-sys-label-large);
      white-space: nowrap;
    }

    :host(.answered) {
      background: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }
  `,
})
export class EnquiryState {
  readonly status = input.required<EnquiryStatus>();
}
