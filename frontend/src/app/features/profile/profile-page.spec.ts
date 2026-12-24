import { ApplicantDetails, ApplicantProfile } from '../../api/models';
import { render, SERVER_ERROR } from '../../shared/render.testing';
import { ProfilePage } from './profile-page';

const DETAILS: ApplicantDetails = {
  fullName: 'Alice Applicant',
  dateOfBirth: '1988-04-12',
  street: '12 Mill Lane',
  postalCode: '10115',
  city: 'Riverton',
  documentType: 'PASSPORT',
  documentNumber: 'P1234567',
};

describe('ProfilePage', () => {
  async function open(profile: ApplicantProfile) {
    const page = render(ProfilePage);
    page.http.expectOne('/api/applicant-profile').flush(profile);
    await page.settle();
    return page;
  }

  it('explains to newcomers why we ask, and has no history yet', async () => {
    const { element } = await open({ status: 'NOT_SUBMITTED', timeline: [] });

    expect(element.querySelector('.intro')?.textContent).toContain('who you are');
    expect(element.querySelector('form')).not.toBeNull();
    expect(element.querySelector('pt-trail')).toBeNull();
  });

  it('sends the details and shows the result right away', async () => {
    const { element, http, send, settle, write } = await open({
      status: 'NOT_SUBMITTED',
      timeline: [],
    });

    write('[formControlName=fullName]', DETAILS.fullName);
    write('[formControlName=dateOfBirth]', DETAILS.dateOfBirth);
    write('[formControlName=street]', DETAILS.street);
    write('[formControlName=postalCode]', DETAILS.postalCode);
    write('[formControlName=city]', DETAILS.city);
    write('[formControlName=documentNumber]', DETAILS.documentNumber);
    send();
    const request = http.expectOne({ url: '/api/applicant-profile', method: 'PUT' });
    expect(request.request.body).toEqual({ ...DETAILS, documentType: 'IDENTITY_CARD' });
    expect(element.querySelector('button')?.disabled).toBe(true);
    request.flush({
      status: 'VERIFIED',
      details: DETAILS,
      timeline: [{ type: 'APPLICANT_VERIFIED', occurredAt: '2026-06-01T10:00:00Z' }],
    } satisfies ApplicantProfile);
    await settle();

    expect(element.querySelector('.done')?.textContent).toContain('Your identity is verified');
    expect(element.querySelector('form')).toBeNull();
    expect(element.querySelector('dl')?.textContent).toContain('12 April 1988');
    expect(element.querySelector('pt-trail')?.textContent).toContain('Your identity is verified');
  });

  it('does not send incomplete details', async () => {
    const { element, http, send } = await open({ status: 'NOT_SUBMITTED', timeline: [] });

    send();

    http.expectNone({ url: '/api/applicant-profile', method: 'PUT' });
    expect(element.querySelectorAll('mat-error').length).toBe(6);
  });

  it('lets the applicant wait without a form', async () => {
    const { element } = await open({ status: 'IN_VERIFICATION', details: DETAILS, timeline: [] });

    expect(element.querySelector('[role=status]')?.textContent).toContain('A clerk is checking');
    expect(element.querySelector('form')).toBeNull();
  });

  it('shows why the details were rejected, and keeps them for correcting', async () => {
    const { element } = await open({
      status: 'REJECTED',
      details: DETAILS,
      rejectionReason: 'The document has expired.',
      timeline: [],
    });

    expect(element.querySelector('.problem')?.textContent).toContain('The document has expired.');
    const name = element.querySelector<HTMLInputElement>('[formControlName=fullName]');
    expect(name?.value).toBe('Alice Applicant');
  });

  it('keeps the form when sending fails', async () => {
    const { element, http, send, settle } = await open({
      status: 'REJECTED',
      details: DETAILS,
      timeline: [],
    });

    send();
    http.expectOne({ url: '/api/applicant-profile', method: 'PUT' }).flush(null, SERVER_ERROR);
    await settle();

    expect(element.querySelector('[role=alert]')).not.toBeNull();
    expect(element.querySelector('button')?.disabled).toBe(false);
  });

  it('offers to try again when the profile cannot be loaded', async () => {
    const { element, fixture, http, settle } = render(ProfilePage);
    expect(element.querySelector('.skeleton')).not.toBeNull();
    http.expectOne('/api/applicant-profile').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/applicant-profile');
    });
  });
});
