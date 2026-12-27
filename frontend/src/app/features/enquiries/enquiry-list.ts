import { Component, inject, resource } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { Api } from '../../api/api';
import { listMyEnquiries } from '../../api/functions';
import { formatDateTime } from '../../shared/dates';
import { ErrorNotice } from '../../shared/error-notice';
import { EnquiryState } from './enquiry-state';

/** The applicant's own questions. */
@Component({
  selector: 'pt-enquiry-list',
  imports: [EnquiryState, ErrorNotice, MatButton, RouterLink],
  templateUrl: './enquiry-list.html',
  styleUrl: '../../shared/case-list.scss',
})
export class EnquiryList {
  private readonly api = inject(Api);

  protected readonly enquiries = resource({ loader: () => this.api.invoke(listMyEnquiries) });
  protected readonly formatDateTime = formatDateTime;
}
