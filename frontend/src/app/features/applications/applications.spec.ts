import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import {
  Appeal,
  Application,
  ApplicationData,
  ApplicationDetails,
  ApplicationStatus,
  DocumentSlot,
  SiteVisit,
  VerificationStatus,
} from '../../api/models';
import { render, SERVER_ERROR } from '../../shared/render.testing';
import { AppealForm } from './appeal-form';
import { ApplicationForm } from './application-form';
import { ApplicationList } from './application-list';
import { ApplicationPage } from './application-page';
import { DocumentUpload } from './document-upload';

const APPLICATION: Application = {
  id: 'a1',
  reference: 'PT-2026-000001',
  permitType: 'RENOVATION',
  siteAddress: '12 Mill Lane',
  status: 'DRAFT',
  createdAt: '2026-06-01T10:00:00Z',
};
const DATA: ApplicationData = {
  permitType: 'RENOVATION',
  siteAddress: '12 Mill Lane',
  region: 'SOUTH',
  description: 'New windows for the front.',
  estimatedCost: 48000,
  heritageZone: false,
  floodZone: false,
};
const PHOTOS: DocumentSlot = {
  type: 'PHOTOS',
  uploadable: true,
  needed: false,
  document: { filename: 'photos.pdf', size: 2048, uploadedAt: '2026-06-01T10:00:00Z' },
};
const NO_DEED: DocumentSlot = { type: 'OWNERSHIP_PROOF', uploadable: true, needed: true };

describe('ApplicationList', () => {
  it('lists own applications with their status', async () => {
    const { element, http, settle } = render(ApplicationList);
    expect(element.querySelector('.skeleton')).not.toBeNull();

    http
      .expectOne('/api/applications/mine')
      .flush([APPLICATION, { ...APPLICATION, id: 'a2', status: 'AWAITING_DOCUMENTS' }]);
    await settle();

    const link = element.querySelector('li a');
    expect(link?.getAttribute('href')).toBe('/applications/a1');
    expect(link?.textContent?.trim()).toBe('Renovation, 12 Mill Lane');
    expect([...element.querySelectorAll('pt-status-chip')].map((c) => c.textContent)).toEqual([
      'Draft',
      'Waiting for you',
    ]);
    expect(element.querySelector('pt-status-chip.attention')).not.toBeNull();
  });

  it('tells newcomers how it works', async () => {
    const { element, http, settle } = render(ApplicationList);

    http.expectOne('/api/applications/mine').flush([]);
    await settle();

    expect(element.querySelector('.empty')?.textContent).toContain("haven't applied");
  });

  it('offers to try again after a failure', async () => {
    const { element, fixture, http, settle } = render(ApplicationList);
    http.expectOne('/api/applications/mine').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/applications/mine');
    });
  });
});

describe('ApplicationForm', () => {
  it('starts a draft and opens it', async () => {
    const { http, send, settle, write } = render(ApplicationForm);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    write('[formControlName=siteAddress]', '12 Mill Lane');
    write('[formControlName=description]', 'New windows for the front.');
    write('[formControlName=estimatedCost]', '48000');
    send();
    send();

    // Sending twice in a row must not create two drafts.
    const request = http.expectOne({ url: '/api/applications', method: 'POST' });
    expect(request.request.body).toEqual({ ...DATA, region: 'NORTH' });
    request.flush(APPLICATION);
    await settle();

    expect(navigate).toHaveBeenCalledWith(['/applications', 'a1']);
  });

  it('points out what is missing', () => {
    const { element, http, send, write } = render(ApplicationForm);

    write('[formControlName=estimatedCost]', '12.50');
    send();

    http.expectNone('/api/applications');
    expect([...element.querySelectorAll('mat-error')].map((e) => e.textContent)).toEqual([
      'Enter the full address.',
      'Write at least 10 characters.',
      'Enter a whole number, without cents.',
    ]);
  });

  it('changes an existing draft', async () => {
    const { element, http, send, settle } = render(ApplicationForm, { applicationId: 'a1' });
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http
      .expectOne('/api/applications/a1')
      .flush({ application: APPLICATION, data: DATA, withdrawable: false, timeline: [] });
    await settle();
    expect(element.querySelector('h1')?.textContent).toBe('Change your application');
    expect(element.querySelector('textarea')?.value).toBe('New windows for the front.');

    send();

    const request = http.expectOne({ url: '/api/applications/a1', method: 'PUT' });
    expect(request.request.body).toEqual(DATA);
  });

  it('explains when the draft cannot be opened or saved', async () => {
    const { element, http, settle } = render(ApplicationForm, { applicationId: 'a1' });
    http.expectOne('/api/applications/a1').flush(null, SERVER_ERROR);
    await settle();
    expect(element.querySelector('[role=alert]')).not.toBeNull();
    expect(element.querySelector('form')).toBeNull();
  });

  it('keeps the text when saving fails', async () => {
    const { element, http, send, settle, write } = render(ApplicationForm);
    write('[formControlName=siteAddress]', '12 Mill Lane');
    write('[formControlName=description]', 'New windows for the front.');
    write('[formControlName=estimatedCost]', '48000');

    send();
    http.expectOne('/api/applications').flush(null, SERVER_ERROR);
    await settle();

    expect(element.querySelector('[role=alert]')).not.toBeNull();
    expect(element.querySelector('textarea')?.value).toContain('windows');
  });
});

describe('ApplicationPage', () => {
  async function open(
    status: ApplicationStatus,
    slots: DocumentSlot[],
    profile: VerificationStatus = 'VERIFIED',
    visits: SiteVisit[] = [],
    more: Partial<ApplicationDetails> = {},
    appeals: Appeal[] = [],
  ) {
    const page = render(ApplicationPage, { applicationId: 'a1' });
    async function answer(currentStatus = status, note?: string) {
      page.http.expectOne('/api/applications/a1').flush({
        application: { ...APPLICATION, status: currentStatus },
        data: DATA,
        withdrawable: false,
        timeline:
          currentStatus === 'DRAFT' ? [] : [{ type: currentStatus, occurredAt: '2026-06-01' }],
        ...more,
      } satisfies ApplicationDetails);
      page.http.expectOne('/api/applications/a1/documents').flush({ slots, note });
      page.http.expectOne('/api/applications/a1/visits').flush(visits);
      page.http.expectOne('/api/applications/a1/appeals').flush(appeals);
      if (currentStatus === 'DRAFT') {
        // Asked for only after the other two answers have arrived.
        await vi.waitFor(() =>
          page.http.expectOne('/api/applicant-profile').flush({ status: profile, timeline: [] }),
        );
      }
      await page.settle();
    }
    await answer(status, 'The photos are blurred.');
    const button = (label: string) =>
      [...page.element.querySelectorAll('button')].find((b) => b.textContent?.trim() === label);
    return { ...page, answer, button };
  }

  it('submits a draft and shows what happens next', async () => {
    const { answer, button, element, fixture, http } = await open('DRAFT', [PHOTOS, NO_DEED]);
    expect(element.querySelector('.actions')?.textContent).toContain('One document is');
    expect(element.querySelector('pt-trail')).toBeNull();
    expect(element.querySelector('a[href="/applications/a1/edit"]')).not.toBeNull();

    button('Submit application')?.click();
    http.expectOne({ url: '/api/applications/a1/submit', method: 'POST' }).flush(null);
    await vi.waitFor(async () => {
      fixture.detectChanges();
      await answer('IN_DOCUMENT_CHECK');
    });

    expect(element.querySelector('pt-state-notice')?.textContent).toContain('A clerk is checking');
    expect(element.querySelector('pt-trail')).not.toBeNull();
    expect(button('Submit application')).toBeUndefined();
  });

  it('counts several missing documents, and none', async () => {
    const two = await open('DRAFT', [NO_DEED, { ...NO_DEED, type: 'SITE_PLAN' }]);
    expect(two.element.querySelector('.actions')?.textContent).toContain('2 documents are');

    TestBed.resetTestingModule();
    const none = await open('DRAFT', [PHOTOS]);
    expect(none.element.querySelector('.actions .hint')).toBeNull();
  });

  it('asks for verification before submitting', async () => {
    const { button, element } = await open('DRAFT', [PHOTOS], 'NOT_SUBMITTED');

    expect(element.querySelector('pt-state-notice a')?.getAttribute('href')).toBe('/profile');
    expect(button('Submit application')?.disabled).toBe(true);
  });

  it('sends requested documents only when all are there', async () => {
    const waiting = await open('AWAITING_DOCUMENTS', [{ ...PHOTOS, needed: true }]);
    expect(waiting.element.querySelector('pt-state-notice')?.textContent).toContain('blurred');
    expect(waiting.element.textContent).toContain('Please send a new version');
    expect(waiting.button('Send documents')?.disabled).toBe(true);

    TestBed.resetTestingModule();
    const ready = await open('AWAITING_DOCUMENTS', [PHOTOS]);
    ready.button('Send documents')?.click();
    ready.http
      .expectOne('/api/applications/a1/documents/resubmission')
      .flush('{"code": "TOO_LATE", "detail": "This isn\'t possible any more."}', {
        status: 409,
        statusText: 'Conflict',
      });
    await ready.settle();

    expect(ready.element.querySelector('[role=alert]')?.textContent).toContain('any more');
  });

  it('asks for nothing once the application is closed', async () => {
    const { element } = await open('WITHDRAWN', [{ ...NO_DEED, uploadable: false }]);

    expect(element.querySelector('pt-document-upload')?.textContent).toContain('Not uploaded');
    expect(element.textContent).not.toContain('Not uploaded yet');
  });

  it.each([
    ['IN_REVIEW', 'Your documents are complete.'],
    ['AWAITING_INSPECTION', 'An inspector visits the site.'],
    ['AWAITING_DECISION', 'We have everything we need.'],
    ['REJECTED_INCOMPLETE', 'We had to reject this application.'],
    ['CANCELLED_UNPAID', 'We closed this application.'],
    ['WITHDRAWN', 'You withdrew this application.'],
  ] as const)('explains the status %s', async (status, expected) => {
    const { element } = await open(status, [{ ...PHOTOS, uploadable: false }]);

    expect(element.querySelector('pt-state-notice')?.textContent).toContain(expected);
    expect(element.querySelector('input[type=file]')).toBeNull();
  });

  it('shows what to repair and lets the applicant report the repairs', async () => {
    const { answer, button, element, fixture, http } = await open(
      'AWAITING_REMEDIATION',
      [{ ...PHOTOS, uploadable: false }],
      'VERIFIED',
      [
        {
          number: 1,
          visitAt: '2026-06-01T10:00:00Z',
          outcome: 'REMEDIABLE',
          report: 'The railing is loose.',
        },
      ],
    );
    expect(element.querySelector('pt-visit-list')?.textContent).toContain('The railing is loose.');

    button('The repairs are done')?.click();
    http.expectOne('/api/applications/a1/remediation-completed').flush(null);
    await vi.waitFor(async () => {
      fixture.detectChanges();
      await answer('AWAITING_INSPECTION');
    });

    expect(button('The repairs are done')).toBeUndefined();
  });

  it('takes the fee', async () => {
    const { answer, button, element, fixture, http } = await open(
      'AWAITING_PAYMENT',
      [{ ...PHOTOS, uploadable: false }],
      'VERIFIED',
      [],
      { fee: 1148 },
    );
    expect(element.textContent).toContain('No real money moves.');
    expect(element.querySelector('pt-project-facts')?.textContent).toContain('€1,148');

    button('Pay €1,148')?.click();
    http.expectOne({ url: '/api/applications/a1/payment', method: 'POST' }).flush(null);
    await vi.waitFor(async () => {
      fixture.detectChanges();
      await answer('IN_DOCUMENT_CHECK');
    });

    expect(button('Pay €1,148')).toBeUndefined();
  });

  it('withdraws only after a second click', async () => {
    const { button, element, fixture, http } = await open(
      'IN_REVIEW',
      [{ ...PHOTOS, uploadable: false }],
      'VERIFIED',
      [],
      { withdrawable: true },
    );

    button('Withdraw application')?.click();
    fixture.detectChanges();
    expect(element.textContent).toContain("you can't bring it back");
    button('Keep it')?.click();
    fixture.detectChanges();
    http.expectNone('/api/applications/a1/withdrawal');

    button('Withdraw application')?.click();
    fixture.detectChanges();
    button('Yes, withdraw it')?.click();
    http.expectOne({ url: '/api/applications/a1/withdrawal', method: 'POST' });
  });

  it('hands over the permit', async () => {
    const { element } = await open('APPROVED', [{ ...PHOTOS, uploadable: false }], 'VERIFIED', [], {
      decisionReason: 'Keep the old trees.',
      permit: { number: 'BP-2026-000001', issuedOn: '2026-06-09', expiresOn: '2029-06-09' },
    });

    const notice = element.querySelector('pt-state-notice.good')?.textContent;
    expect(notice).toContain('BP-2026-000001');
    expect(notice).toContain('9 June 2029');
    expect(notice).toContain('Keep the old trees.');
    expect(element.querySelector('#withdraw-heading')).toBeNull();
  });

  it('explains a rejection, and an approval without a message', async () => {
    const rejected = await open('REJECTED', [], 'VERIFIED', [], {
      decisionReason: 'Too close to the river.',
    });
    expect(rejected.element.querySelector('pt-state-notice.bad')?.textContent).toContain(
      'Too close to the river.',
    );

    TestBed.resetTestingModule();
    const approved = await open('APPROVED', []);
    expect(approved.element.querySelector('pt-state-notice')?.textContent?.trim()).toBe(
      'Your project is approved.',
    );
  });

  const APPEAL: Appeal = {
    grounds: 'The river is 200 metres away.',
    filedAt: '2026-06-10T10:00:00Z',
    reasons: [],
    votes: [],
  };

  it('lets the applicant appeal while there is time', async () => {
    const { answer, element, fixture, http, write } = await open('REJECTED', [], 'VERIFIED', [], {
      decisionReason: 'Too close to the river.',
      appealUntil: '2026-07-09T10:00:00Z',
    });
    expect(element.querySelector('pt-appeal-form')?.textContent).toContain('until 9 Jul 2026');

    write('textarea', 'The river is 200 metres away.');
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    http.expectOne({ url: '/api/applications/a1/appeals', method: 'POST' }).flush(null);
    await vi.waitFor(async () => {
      fixture.detectChanges();
      await answer('REJECTED_FINAL');
    });

    expect(element.querySelector('pt-state-notice.bad')?.textContent).toContain('final');
  });

  it('withdraws an appeal only after a second click', async () => {
    const { button, element, fixture, http } = await open('IN_APPEAL', [], 'VERIFIED', [], {}, [
      APPEAL,
    ]);
    expect(element.querySelector('pt-state-notice')?.textContent).toContain('looking at your');
    expect(element.querySelector('pt-appeal-view')?.textContent).toContain('200 metres');

    button('Withdraw appeal')?.click();
    fixture.detectChanges();
    expect(element.textContent).toContain("You can't appeal a second time.");
    button('Yes, withdraw the appeal')?.click();

    http.expectOne({ url: '/api/applications/a1/appeals/withdrawal', method: 'POST' });
  });

  it('says that a case officer decides again after an appeal', async () => {
    const { button, element } = await open('AWAITING_DECISION', [], 'VERIFIED', [], {}, [
      { ...APPEAL, outcome: 'REMANDED', reasons: ['Measure it again.'] },
    ]);

    expect(element.querySelector('pt-state-notice')?.textContent).toMatch(/application\s+again\./);
    expect(element.querySelector('pt-appeal-view')?.textContent).toContain('Measure it again.');
    expect(button('Withdraw appeal')).toBeUndefined();
  });

  it('explains when the application does not exist', async () => {
    const { element, http, settle } = render(ApplicationPage, { applicationId: 'a1' });
    expect(element.querySelector('.skeleton')).not.toBeNull();
    http.expectOne('/api/applications/a1/documents').flush({ slots: [] });
    http.expectOne('/api/applications/a1/visits').flush([]);
    http.expectOne('/api/applications/a1/appeals').flush([]);
    http
      .expectOne('/api/applications/a1')
      .flush(
        { code: 'APPLICATION_NOT_FOUND', detail: "We couldn't find this application." },
        { status: 404, statusText: 'Not Found' },
      );
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain("couldn't find");
  });
});

describe('AppealForm', () => {
  const open = () => render(AppealForm, { applicationId: 'a1', until: '2026-07-09T10:00:00Z' });

  it('sends the grounds once', async () => {
    const { fixture, http, send, write } = open();
    const sent = vi.fn();
    fixture.componentInstance.sent.subscribe(sent);

    write('textarea', '  The river is 200 metres away.  ');
    send();
    send();

    const request = http.expectOne('/api/applications/a1/appeals');
    expect(request.request.body).toEqual({ grounds: 'The river is 200 metres away.' });
    request.flush(null);
    await vi.waitFor(() => expect(sent).toHaveBeenCalledOnce());
  });

  it('asks for more than a few words', () => {
    const { element, http, send, write } = open();

    write('textarea', 'I disagree.');
    send();

    http.expectNone('/api/applications/a1/appeals');
    expect(element.querySelector('mat-error')?.textContent).toContain('20 characters');
  });

  it('keeps the text when sending fails', async () => {
    const { element, http, send, settle, write } = open();
    write('textarea', 'The river is 200 metres away.');
    send();

    http
      .expectOne('/api/applications/a1/appeals')
      .flush('{"code": "NOT_APPEALABLE", "detail": "You can\'t appeal right now."}', {
        status: 409,
        statusText: 'Conflict',
      });
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain("can't appeal right now");
    expect(element.querySelector('textarea')?.value).toBe('The river is 200 metres away.');
  });
});

describe('DocumentUpload', () => {
  function open(slot: DocumentSlot) {
    const page = render(DocumentUpload, { applicationId: 'a1', slot });
    const uploaded = vi.fn();
    page.fixture.componentInstance.uploaded.subscribe(uploaded);
    const picker = page.element.querySelector<HTMLInputElement>('input[type=file]');
    function choose(...files: File[]) {
      if (picker) {
        Object.defineProperty(picker, 'files', { value: files, configurable: true });
        picker.dispatchEvent(new Event('change'));
        page.fixture.detectChanges();
      }
    }
    return { ...page, choose, picker, uploaded };
  }

  it('uploads the chosen file', async () => {
    const { choose, element, http, picker, settle, uploaded } = open(NO_DEED);
    const click = vi.spyOn(picker as HTMLInputElement, 'click');
    const button = element.querySelector('button');
    expect(button?.getAttribute('aria-label')).toBe('Upload proof of ownership');
    button?.click();
    expect(click).toHaveBeenCalledOnce();

    choose(new File(['%PDF-'], 'deed.pdf'));
    expect(button?.disabled).toBe(true);
    const request = http.expectOne({
      url: '/api/applications/a1/documents/OWNERSHIP_PROOF',
      method: 'PUT',
    });
    const sent = (request.request.body as FormData).get('file') as File;
    expect(sent.name).toBe('deed.pdf');
    request.flush(null);
    await settle();

    expect(uploaded).toHaveBeenCalledOnce();
    expect(button?.disabled).toBe(false);
  });

  it('does nothing when no file was chosen', () => {
    const { choose, http } = open(NO_DEED);

    choose();

    http.expectNone('/api/applications/a1/documents/OWNERSHIP_PROOF');
  });

  it('refuses large files before sending them', () => {
    const { choose, element, http } = open(PHOTOS);
    const large = new File([], 'movie.pdf');
    Object.defineProperty(large, 'size', { value: 10 * 1024 * 1024 + 1 });

    choose(large);

    http.expectNone('/api/applications/a1/documents/PHOTOS');
    expect(element.querySelector('[role=alert]')?.textContent).toContain('larger than 10 MB');
  });

  it('shows why a file was refused', async () => {
    const { choose, element, http, settle, uploaded } = open(PHOTOS);

    choose(new File(['MZ'], 'photos.exe'));
    http
      .expectOne('/api/applications/a1/documents/PHOTOS')
      .flush('{"code": "FILE_TYPE_NOT_SUPPORTED", "detail": "We can only read PDF."}', {
        status: 400,
        statusText: 'Bad Request',
      });
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('We can only read PDF.');
    expect(uploaded).not.toHaveBeenCalled();
  });
});
