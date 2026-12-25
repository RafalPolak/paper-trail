import { HttpTestingController } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter, Router } from '@angular/router';
import { ApplicantDetails, DocumentSlot, TaskClaim, TaskDetails } from '../../api/models';
import { fakeSignIn } from '../../core/auth/session.testing';
import { TASK_FORMS } from './task-forms';
import { TaskPage } from './task-page';

const BOB: ApplicantDetails = {
  fullName: 'Robert Applicant',
  dateOfBirth: '1975-11-03',
  street: '3 Harbour Street',
  postalCode: '10117',
  city: 'Riverton',
  documentType: 'DRIVING_LICENCE',
  documentNumber: 'DL77312208',
};

function details(claim: TaskClaim): TaskDetails {
  return {
    task: {
      id: 'task-1',
      name: 'Answer enquiry',
      formKey: 'pt:answer-enquiry',
      reference: 'EN-2026-000001',
      title: 'Garden shed',
      createdAt: '2026-06-01T10:00:00Z',
      dueAt: '2026-06-04T10:00:00Z',
      claim,
    },
    context: {
      formKey: 'pt:answer-enquiry',
      applicantName: 'Alice Applicant',
      question: 'Do I need a permit?',
      submittedAt: '2026-06-01T10:00:00Z',
    },
  };
}

describe('TaskPage', () => {
  let fixture: ComponentFixture<TaskPage>;
  let http: HttpTestingController;
  let element: HTMLElement;
  let navigate: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [...fakeSignIn().providers, provideRouter([])] });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(TaskPage);
    fixture.componentRef.setInput('taskId', 'task-1');
    fixture.detectChanges();
    http = TestBed.inject(HttpTestingController);
    element = fixture.nativeElement as HTMLElement;
  });

  /** Lets requests, lazy loading and rendering settle. */
  async function settle() {
    await fixture.whenStable();
    await Promise.all(Object.values(TASK_FORMS).map((load) => load()));
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function open(claim: TaskClaim) {
    http.expectOne('/api/tasks/task-1').flush(details(claim));
    await settle();
  }

  const button = (label: string) =>
    [...element.querySelectorAll('button')].find((b) => b.textContent?.trim() === label);
  const answerField = () => element.querySelector('textarea') as HTMLTextAreaElement;

  function write(answer: string) {
    answerField().value = answer;
    answerField().dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  it('shows the case, but no way to answer before claiming', async () => {
    await open('OPEN');

    expect(element.querySelector('h1')?.textContent).toBe('Garden shed');
    expect(element.textContent).toContain('Question from Alice Applicant');
    expect(answerField().disabled).toBe(true);
    expect(button('Send answer')?.disabled).toBe(true);
  });

  it('unlocks the form after claiming', async () => {
    await open('OPEN');

    button('Claim task')?.click();
    http.expectOne({ url: '/api/tasks/task-1/claim', method: 'POST' }).flush(null);
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/tasks/task-1').flush(details('MINE'));
    });
    await settle();

    expect(answerField().disabled).toBe(false);
  });

  it('explains when a colleague was faster', async () => {
    await open('OPEN');

    button('Claim task')?.click();
    http
      .expectOne('/api/tasks/task-1/claim')
      .flush(
        '{"code": "TASK_ALREADY_CLAIMED", "detail": "A colleague has just taken this task."}',
        { status: 409, statusText: 'Conflict' },
      );
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('A colleague has just');
  });

  it('shows that a colleague is working on it', async () => {
    await open('COLLEAGUE');

    expect(element.querySelector('.colleague')).not.toBeNull();
    expect(button('Claim task')).toBeUndefined();
  });

  it('gives a task back and returns to the group inbox', async () => {
    await open('MINE');

    button('Give back to group')?.click();
    http.expectOne({ url: '/api/tasks/task-1/claim', method: 'DELETE' }).flush(null);
    await settle();

    expect(navigate).toHaveBeenCalledWith('/inbox?tab=group');
  });

  it('sends the answer, confirms it and returns to the inbox', async () => {
    const confirm = vi.spyOn(TestBed.inject(MatSnackBar), 'open');
    await open('MINE');

    write('  No, sheds below 15 square metres are fine.  ');
    button('Send answer')?.click();
    const request = http.expectOne('/api/tasks/task-1/completion');
    expect(request.request.body).toEqual({
      formKey: 'pt:answer-enquiry',
      answer: 'No, sheds below 15 square metres are fine.',
    });
    request.flush(null);
    await settle();

    expect(confirm.mock.calls[0][0]).toContain('Answer saved');
    expect(navigate).toHaveBeenCalledWith('/inbox');
  });

  it('keeps an answer that is too short', async () => {
    await open('MINE');

    write('No.');
    button('Send answer')?.click();
    fixture.detectChanges();

    http.expectNone('/api/tasks/task-1/completion');
    expect(element.querySelector('mat-error')?.textContent).toContain('at least 10 characters');
  });

  it('keeps the text when sending fails', async () => {
    await open('MINE');

    write('No, sheds below 15 square metres are fine.');
    button('Send answer')?.click();
    http
      .expectOne('/api/tasks/task-1/completion')
      .flush(null, { status: 503, statusText: 'Unavailable' });
    await settle();

    expect(element.querySelector('[role=alert]')).not.toBeNull();
    expect(answerField().value).toContain('15 square metres');
    expect(answerField().disabled).toBe(false);
  });

  it('explains when the task is gone', async () => {
    http
      .expectOne('/api/tasks/task-1')
      .flush(
        { code: 'TASK_NOT_FOUND', detail: "This task is already done, or it isn't one of yours." },
        { status: 404, statusText: 'Not Found' },
      );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('already done');
  });

  describe('with the identity form', () => {
    beforeEach(async () => {
      http.expectOne('/api/tasks/task-1').flush({
        task: { ...details('MINE').task, formKey: 'pt:verify-identity', title: 'Robert Applicant' },
        context: {
          formKey: 'pt:verify-identity',
          accountName: 'Bob Applicant',
          details: BOB,
          findings: ['NAME_DIFFERS', 'WEAK_DOCUMENT'],
          submittedAt: '2026-06-01T10:00:00Z',
        },
      } satisfies TaskDetails);
      await settle();
    });

    function choose(decision: 'confirm' | 'reject') {
      element.querySelector<HTMLInputElement>(`input[value=${decision}]`)?.click();
      fixture.detectChanges();
    }

    it('shows what to compare and why', () => {
      expect(element.querySelector('dl')?.textContent).toContain('Robert Applicant');
      expect(element.querySelector('dl')?.textContent).toContain('Bob Applicant');
      expect([...element.querySelectorAll('li')].map((li) => li.textContent)).toEqual([
        'The name differs from the one in the account.',
        'A driving licence proves less than an identity card or passport.',
      ]);
      expect(button('Save decision')?.disabled).toBe(true);
    });

    it('confirms without asking for a reason', async () => {
      choose('confirm');
      expect(element.querySelector('textarea')).toBeNull();

      button('Save decision')?.click();
      const request = http.expectOne('/api/tasks/task-1/completion');
      expect(request.request.body).toEqual({ formKey: 'pt:verify-identity', verified: true });
      request.flush(null);
      await settle();

      expect(navigate).toHaveBeenCalledWith('/inbox');
    });

    it('rejects only with a reason', () => {
      choose('reject');
      write('No.');
      button('Save decision')?.click();
      http.expectNone('/api/tasks/task-1/completion');

      write(' The names do not match. ');
      button('Save decision')?.click();

      expect(http.expectOne('/api/tasks/task-1/completion').request.body).toEqual({
        formKey: 'pt:verify-identity',
        verified: false,
        reason: 'The names do not match.',
      });
    });
  });

  it('only allows deciding after claiming', async () => {
    http.expectOne('/api/tasks/task-1').flush({
      task: { ...details('OPEN').task, formKey: 'pt:verify-identity' },
      context: {
        formKey: 'pt:verify-identity',
        accountName: 'Bob Applicant',
        details: BOB,
        findings: ['SAME_PERSON'],
        submittedAt: '2026-06-01T10:00:00Z',
      },
    } satisfies TaskDetails);
    await settle();

    expect(element.textContent).toContain('Claim the task to decide.');
    expect(element.querySelector<HTMLInputElement>('input[type=radio]')?.disabled).toBe(true);
  });

  describe('with the document form', () => {
    const PHOTOS: DocumentSlot = {
      type: 'PHOTOS',
      uploadable: false,
      needed: false,
      document: { filename: 'photos.pdf', size: 2048, uploadedAt: '2026-06-01T10:00:00Z' },
    };
    const NO_DEED: DocumentSlot = { type: 'OWNERSHIP_PROOF', uploadable: false, needed: true };

    async function openCheck(
      slots: DocumentSlot[],
      {
        tryLeft = true,
        claim = 'MINE' as TaskClaim,
        previousNote = undefined as string | undefined,
      },
    ) {
      http.expectOne('/api/tasks/task-1').flush({
        task: { ...details(claim).task, formKey: 'pt:verify-documents' },
        context: {
          formKey: 'pt:verify-documents',
          applicationId: 'a1',
          applicantName: 'Alice Applicant',
          data: {
            permitType: 'RENOVATION',
            siteAddress: '12 Mill Lane',
            region: 'NORTH',
            description: 'New windows.',
            estimatedCost: 48000,
            heritageZone: true,
            floodZone: true,
          },
          slots,
          tryLeft,
          previousNote,
        },
      } satisfies TaskDetails);
      await settle();
    }

    const checkboxes = () => [
      ...element.querySelectorAll<HTMLInputElement>('input[type=checkbox]'),
    ];

    function completion() {
      const request = http.expectOne('/api/tasks/task-1/completion');
      request.flush(null);
      return request.request.body as unknown;
    }

    it('accepts documents without problems', async () => {
      await openCheck([PHOTOS], {});
      expect(element.querySelector('dl')?.textContent).toContain('€48,000');
      expect(element.querySelector('dl')?.textContent).toContain('heritage zone, flood zone');
      expect(element.querySelector('pt-stored-file')?.textContent).toContain('photos.pdf');
      expect(element.querySelector('textarea')).toBeNull();

      button('Accept documents')?.click();

      expect(completion()).toEqual({ formKey: 'pt:verify-documents', problems: [] });
    });

    it('asks for missing documents and for those the clerk marks', async () => {
      await openCheck([PHOTOS, NO_DEED], { previousNote: 'Please send the deed.' });
      expect(element.textContent).toContain('Please send the deed.');
      expect(checkboxes().map((box) => [box.checked, box.disabled])).toEqual([
        [false, false],
        [true, true],
      ]);

      checkboxes()[0].click();
      write('Too short');
      button('Ask for documents')?.click();
      http.expectNone('/api/tasks/task-1/completion');
      write('We need the deed and sharper photos.');
      button('Ask for documents')?.click();

      expect(completion()).toEqual({
        formKey: 'pt:verify-documents',
        problems: ['OWNERSHIP_PROOF', 'PHOTOS'],
        note: 'We need the deed and sharper photos.',
      });
    });

    it('lets the clerk change their mind', async () => {
      await openCheck([PHOTOS], {});

      checkboxes()[0].click();
      fixture.detectChanges();
      expect(button('Ask for documents')).toBeDefined();
      checkboxes()[0].click();
      fixture.detectChanges();

      expect(button('Accept documents')).toBeDefined();
    });

    it('warns that the last request rejects the application', async () => {
      const confirm = vi.spyOn(TestBed.inject(MatSnackBar), 'open');
      await openCheck([NO_DEED], { tryLeft: false });
      expect(element.querySelector('.warning')?.textContent).toContain('is rejected');

      write('The deed never arrived.');
      button('Reject application')?.click();
      completion();
      await settle();

      expect(confirm.mock.calls[0][0]).toContain('Application rejected');
    });

    it('only allows deciding after claiming', async () => {
      await openCheck([PHOTOS], { claim: 'OPEN' });

      expect(checkboxes()[0].disabled).toBe(true);
      expect(button('Accept documents')?.disabled).toBe(true);
      expect(element.textContent).toContain('Claim the task to decide.');
    });
  });
});
