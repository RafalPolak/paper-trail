import { Component, inject, resource, signal } from '@angular/core';
import { Api } from '../../api/api';
import { getMyProfile, submitMyProfile } from '../../api/functions';
import { ApplicantDetails } from '../../api/models';
import { ApplicantFacts } from '../../shared/applicant-facts';
import { ErrorNotice } from '../../shared/error-notice';
import { StateNotice } from '../../shared/state-notice';
import { Trail } from '../../shared/trail';
import { ProfileForm } from './profile-form';

/** Who the applicant is, and how far we are with checking it. */
@Component({
  selector: 'pt-profile-page',
  imports: [ApplicantFacts, ErrorNotice, ProfileForm, StateNotice, Trail],
  templateUrl: './profile-page.html',
  styleUrl: './profile-page.scss',
})
export class ProfilePage {
  private readonly api = inject(Api);

  protected readonly profile = resource({ loader: () => this.api.invoke(getMyProfile) });
  protected readonly busy = signal(false);
  protected readonly error = signal<unknown>(undefined);

  protected async send(details: ApplicantDetails): Promise<void> {
    this.busy.set(true);
    this.error.set(undefined);
    try {
      this.profile.set(await this.api.invoke(submitMyProfile, { body: details }));
    } catch (error) {
      this.error.set(error);
    } finally {
      this.busy.set(false);
    }
  }
}
