import { Component, inject, input, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { getEnquiry } from '../../api/functions';
import { ErrorNotice } from '../../shared/error-notice';
import { Trail } from '../../shared/trail';
import { EnquiryState } from './enquiry-state';

/** One question with its answer and history. */
@Component({
  selector: 'pt-enquiry-page',
  imports: [EnquiryState, ErrorNotice, RouterLink, Trail],
  templateUrl: './enquiry-page.html',
  styleUrl: './enquiry-page.scss',
})
export class EnquiryPage {
  private readonly api = inject(Api);

  /** From the address. */
  readonly enquiryId = input.required<string>();

  protected readonly details = resource({
    params: () => this.enquiryId(),
    loader: ({ params }) => this.api.invoke(getEnquiry, { enquiryId: params }),
  });
}
