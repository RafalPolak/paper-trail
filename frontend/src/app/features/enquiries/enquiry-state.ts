import { Component, input } from '@angular/core';
import { EnquiryStatus } from '../../api/models';
import { StatusChip } from '../../shared/status-chip';

/** Whether a question is answered. */
@Component({
  selector: 'pt-enquiry-state',
  imports: [StatusChip],
  template: `
    @if (status() === 'ANSWERED') {
      <pt-status-chip tone="good">Answered</pt-status-chip>
    } @else {
      <pt-status-chip>Waiting for an answer</pt-status-chip>
    }
  `,
})
export class EnquiryState {
  readonly status = input.required<EnquiryStatus>();
}
