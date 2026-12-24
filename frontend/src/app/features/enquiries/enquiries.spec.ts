import { HttpTestingController } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Enquiry } from '../../api/models';
import { fakeSignIn } from '../../core/auth/session.testing';
import { EnquiryList } from './enquiry-list';
import { EnquiryPage } from './enquiry-page';
import { NewEnquiry } from './new-enquiry';

const ENQUIRY: Enquiry = {
  id: 'e1',
  reference: 'EN-2026-000001',
  subject: 'Garden shed',
  status: 'OPEN',
  submittedAt: '2026-06-01T10:00:00Z',
};

function render<T>(component: Type<T>, inputs: Record<string, unknown> = {}) {
  TestBed.configureTestingModule({ providers: [...fakeSignIn().providers, provideRouter([])] });
  const fixture = TestBed.createComponent(component);
  Object.entries(inputs).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
  fixture.detectChanges();
  return {
    fixture,
    element: fixture.nativeElement as HTMLElement,
    http: TestBed.inject(HttpTestingController),
    async settle() {
      // Gives promises after the response time to finish.
      await new Promise((resolve) => setTimeout(resolve));
      await fixture.whenStable();
      fixture.detectChanges();
    },
  };
}

const FAILURE = { status: 500, statusText: 'Server Error' };

describe('EnquiryList', () => {
  it('lists own questions with their state', async () => {
    const { element, http, settle } = render(EnquiryList);
    expect(element.querySelector('.skeleton')).not.toBeNull();

    http
      .expectOne('/api/enquiries/mine')
      .flush([ENQUIRY, { ...ENQUIRY, id: 'e2', status: 'ANSWERED' }]);
    await settle();

    expect(element.querySelector('li a')?.getAttribute('href')).toBe('/enquiries/e1');
    expect(
      [...element.querySelectorAll('pt-enquiry-state')].map((state) => state.textContent),
    ).toEqual(['Waiting for an answer', 'Answered']);
  });

  it('tells newcomers what to ask', async () => {
    const { element, http, settle } = render(EnquiryList);

    http.expectOne('/api/enquiries/mine').flush([]);
    await settle();

    expect(element.querySelector('.empty')?.textContent).toContain('Not sure whether');
  });

  it('offers to try again after a failure', async () => {
    const { element, fixture, http, settle } = render(EnquiryList);
    http.expectOne('/api/enquiries/mine').flush(null, FAILURE);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/enquiries/mine');
    });
  });
});

describe('EnquiryPage', () => {
  it('shows the answer first, then the question and the history', async () => {
    const { element, http, settle } = render(EnquiryPage, { enquiryId: 'e1' });
    expect(element.querySelector('.skeleton')).not.toBeNull();

    http.expectOne('/api/enquiries/e1').flush({
      enquiry: { ...ENQUIRY, status: 'ANSWERED' },
      question: 'Do I need a permit?',
      answer: 'No, you do not.',
      timeline: [{ type: 'ENQUIRY_SUBMITTED', occurredAt: ENQUIRY.submittedAt }],
    });
    await settle();

    expect([...element.querySelectorAll('.text')].map((text) => text.textContent)).toEqual([
      'No, you do not.',
      'Do I need a permit?',
    ]);
    expect(element.querySelectorAll('pt-trail li').length).toBe(1);
  });

  it('leaves the answer out while there is none', async () => {
    const { element, http, settle } = render(EnquiryPage, { enquiryId: 'e1' });

    http
      .expectOne('/api/enquiries/e1')
      .flush({ enquiry: ENQUIRY, question: 'Do I need a permit?', timeline: [] });
    await settle();

    expect(element.textContent).not.toContain('Our answer');
  });

  it('explains when the question does not exist', async () => {
    const { element, http, settle } = render(EnquiryPage, { enquiryId: 'e1' });

    http
      .expectOne('/api/enquiries/e1')
      .flush(
        { code: 'ENQUIRY_NOT_FOUND', detail: "We couldn't find this enquiry." },
        { status: 404, statusText: 'Not Found' },
      );
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain("couldn't find");
  });
});

describe('NewEnquiry', () => {
  function open() {
    const page = render(NewEnquiry);
    const write = (selector: string, text: string) => {
      const field = page.element.querySelector<HTMLInputElement>(selector);
      if (field) {
        field.value = text;
        field.dispatchEvent(new Event('input'));
      }
    };
    const send = () => {
      page.element.querySelector('form')?.dispatchEvent(new Event('submit'));
      page.fixture.detectChanges();
    };
    return { ...page, write, send };
  }

  it('sends the question and opens it', async () => {
    const { http, send, settle, write } = open();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    write('input', 'Garden shed');
    write('textarea', 'Do I need a permit for a shed?');
    send();
    send();

    // Sending twice in a row must not ask twice.
    const request = http.expectOne('/api/enquiries');
    expect(request.request.body).toEqual({
      subject: 'Garden shed',
      question: 'Do I need a permit for a shed?',
    });
    request.flush(ENQUIRY);
    await settle();

    expect(navigate).toHaveBeenCalledWith(['/enquiries', 'e1']);
  });

  it('points out what is missing', () => {
    const { element, http, send, write } = open();

    write('input', 'Garden shed');
    write('textarea', 'Why?');
    send();

    http.expectNone('/api/enquiries');
    expect(element.querySelector('mat-error')?.textContent).toContain('at least 10 characters');
  });

  it('keeps the text when sending fails', async () => {
    const { element, http, send, settle, write } = open();

    write('input', 'Garden shed');
    write('textarea', 'Do I need a permit for a shed?');
    send();
    http.expectOne('/api/enquiries').flush(null, FAILURE);
    await settle();

    expect(element.querySelector('[role=alert]')).not.toBeNull();
    expect(element.querySelector('textarea')?.value).toContain('permit');
  });
});
