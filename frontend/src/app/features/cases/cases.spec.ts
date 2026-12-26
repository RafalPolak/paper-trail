import { TestBed } from '@angular/core/testing';
import { ProcessView } from '../../api/models';
import { answerCaseFile, APPLICATION } from '../../shared/case-file.testing';
import { render, SERVER_ERROR } from '../../shared/render.testing';
import { CaseList } from './case-list';
import { CasePage } from './case-page';
import { DIAGRAM_VIEWER, ProcessMap } from './process-map';

const NAMES: Record<string, { $type: string; name?: string }> = {
  Task_BookFee: { $type: 'bpmn:ServiceTask', name: 'Book fee' },
  Task_AssessApplication: { $type: 'bpmn:SubProcess', name: 'Assess application' },
  Task_DepartmentalReview: { $type: 'bpmn:UserTask', name: 'Departmental review' },
  Task_NotifyDelay: { $type: 'bpmn:ServiceTask', name: 'Notify applicant of delay' },
  Gateway_Split: { $type: 'bpmn:ParallelGateway' },
};
const VIEW: ProcessView = {
  name: 'Permit application',
  over: false,
  diagram: '<main/>',
  completedSteps: ['Task_BookFee', 'Gateway_Split'],
  activeSteps: ['Task_AssessApplication', 'Task_DepartmentalReview', 'Task_FromAnotherVersion'],
  failedSteps: ['Task_NotifyDelay'],
};
const OVER: ProcessView = {
  name: 'Document check',
  over: true,
  diagram: '<check/>',
  completedSteps: ['Task_BookFee'],
  activeSteps: [],
  failedSteps: [],
};

/** Stands in for bpmn-js, which needs a real browser to draw. */
class FakeViewer {
  static all: FakeViewer[] = [];
  markers: [string, string][] = [];
  imported = '';
  zoom = vi.fn();
  stepZoom = vi.fn();
  destroy = vi.fn();

  constructor() {
    FakeViewer.all.push(this);
  }

  async importXML(xml: string) {
    if (xml === '<broken/>') {
      throw new Error('no diagram');
    }
    this.imported = xml;
  }

  get(service: string) {
    return {
      canvas: {
        addMarker: (id: string, marker: string) => this.markers.push([id, marker]),
        zoom: this.zoom,
      },
      elementRegistry: { get: (id: string) => NAMES[id] && { businessObject: NAMES[id] } },
      zoomScroll: { toggle: vi.fn(), stepZoom: this.stepZoom },
    }[service];
  }
}

beforeEach(() => {
  FakeViewer.all = [];
  TestBed.overrideProvider(DIAGRAM_VIEWER, { useValue: () => Promise.resolve(FakeViewer) });
});

const buttonIn = (element: HTMLElement, label: string) =>
  [...element.querySelectorAll('button')].find((b) => b.textContent?.trim() === label);

describe('CaseList', () => {
  it('lists open cases, and closed ones on demand', async () => {
    const { element, fixture, http, settle } = render(CaseList);
    expect(element.querySelector('.skeleton')).not.toBeNull();
    http
      .expectOne('/api/cases?open=true&size=100')
      .flush({ items: [{ application: APPLICATION, applicantName: 'Alice Applicant' }], total: 7 });
    await settle();

    expect(element.querySelector('li a')?.getAttribute('href')).toBe('/cases/a1');
    expect(element.querySelector('li')?.textContent).toContain('Alice Applicant');
    expect(element.querySelector('pt-status-chip')?.textContent).toBe('Ready to decide');
    expect(element.textContent).toContain('Showing the newest 1 of 7 cases.');

    fixture.componentRef.setInput('closed', 'true');
    fixture.detectChanges();
    http.expectOne('/api/cases?open=false&size=100').flush({ items: [], total: 0 });
    await settle();
    expect(element.querySelector('.empty')?.textContent).toContain('No case is closed yet.');
  });

  it('says when nothing is open, and offers to try again after a failure', async () => {
    const { element, fixture, http, settle } = render(CaseList);
    http.expectOne('/api/cases?open=true&size=100').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/cases?open=true&size=100').flush({ items: [], total: 0 });
    });
    await settle();

    expect(element.querySelector('.empty')?.textContent).toContain('No case is open right now.');
  });
});

describe('ProcessMap', () => {
  it('marks steps in the diagram and names them in words', async () => {
    const { element, settle } = render(ProcessMap, { view: VIEW });
    await settle();

    const [viewer] = FakeViewer.all;
    expect(viewer.imported).toBe('<main/>');
    expect(viewer.markers).toEqual([
      ['Task_BookFee', 'pt-done'],
      ['Gateway_Split', 'pt-done'],
      ['Task_AssessApplication', 'pt-running'],
      ['Task_DepartmentalReview', 'pt-running'],
      ['Task_NotifyDelay', 'pt-stuck'],
    ]);
    const summary = element.querySelector('.summary p')?.textContent;
    expect(summary).toContain('Now: Departmental review');
    expect(summary).not.toContain('Assess application');
    expect(summary).toContain('Stuck: Notify applicant of delay.');
  });

  it('is not over while a step waits for its next attempt or is stuck', async () => {
    const waiting = { ...VIEW, activeSteps: [], failedSteps: [] };
    const { element, fixture, settle } = render(ProcessMap, { view: waiting });
    await settle();
    const summary = () => element.querySelector('.summary p')?.textContent?.trim();
    expect(summary()).toBe('In progress.');

    fixture.componentRef.setInput('view', { ...VIEW, activeSteps: [] });
    await settle();

    expect(summary()).toMatch(/^Stuck: Notify applicant of delay/);
  });

  it('zooms with buttons', async () => {
    const { element, settle } = render(ProcessMap, { view: VIEW });
    await settle();
    const [viewer] = FakeViewer.all;
    viewer.zoom.mockClear();

    buttonIn(element, 'Zoom in')?.click();
    buttonIn(element, 'Zoom out')?.click();
    buttonIn(element, 'Show all')?.click();

    expect(viewer.stepZoom.mock.calls).toEqual([[1], [-1]]);
    expect(viewer.zoom).toHaveBeenCalledWith('fit-viewport', 'auto');
  });

  it('draws another process in place of the first and cleans up', async () => {
    const { element, fixture, settle } = render(ProcessMap, { view: VIEW });
    await settle();

    fixture.componentRef.setInput('view', OVER);
    await settle();

    const [first, second] = FakeViewer.all;
    expect(first.destroy).toHaveBeenCalled();
    expect(second.imported).toBe('<check/>');
    expect(element.textContent).toContain('This process is over.');
    fixture.destroy();
    expect(second.destroy).toHaveBeenCalled();
  });

  it('says so when a diagram cannot be drawn', async () => {
    const { element, settle } = render(ProcessMap, { view: { ...OVER, diagram: '<broken/>' } });
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain("can't draw");
  });
});

describe('CasePage', () => {
  function open(processes: ProcessView[] = [VIEW, OVER]) {
    const page = render(CasePage, { applicationId: 'a1' });
    page.http.expectOne('/api/cases/a1/processes').flush(processes);
    return page;
  }

  it('shows the case, its history and where it is', async () => {
    const { element, fixture, http, settle } = open();
    answerCaseFile(http);
    await settle();
    await settle();

    expect(element.querySelector('h1')?.textContent).toBe('Extension, 12 Mill Lane');
    expect(element.querySelector('pt-project-facts')?.textContent).toContain('High');
    expect(element.querySelector('pt-project-facts')?.textContent).toContain('€800');
    const [submitted, fee] = element.querySelectorAll('pt-trail li');
    expect(submitted.textContent).toContain('Application submitted');
    expect(submitted.textContent).toContain('by alice');
    expect(fee.textContent).not.toContain('by');
    expect(element.querySelector('#decision-heading')).toBeNull();
    // The finished document check comes last, but the main process is where something happens.
    expect(FakeViewer.all.at(-1)?.imported).toBe('<main/>');

    const toggles = element.querySelectorAll<HTMLButtonElement>('mat-button-toggle button');
    toggles[1].click();
    fixture.detectChanges();
    await settle();
    expect(FakeViewer.all.at(-1)?.imported).toBe('<check/>');
  });

  it('shows who decided and who signed', async () => {
    const { element, http, settle } = open([OVER]);
    answerCaseFile(http, {
      details: {
        decision: {
          approved: true,
          decidedBy: 'oscar',
          decidedAt: '2026-06-09T10:00:00Z',
          signedBy: 'sam',
          reason: 'Solid plans.',
        },
        permit: { number: 'BP-2026-000001', issuedOn: '2026-06-09', expiresOn: '2029-06-09' },
      },
    });
    await settle();

    const decision = element.querySelector('[aria-labelledby=decision-heading]')?.textContent;
    expect(decision).toContain('Approved');
    expect(decision).toContain('by oscar');
    expect(decision).toContain('Signed by sam');
    expect(decision).toContain('Solid plans.');
    // Not part of the decision, because an appeal may have overruled it.
    expect(element.querySelector('[aria-labelledby=permit-heading]')?.textContent).toContain(
      'BP-2026-000001, valid until 9 June 2029',
    );
    expect(element.querySelector('mat-button-toggle-group')).toBeNull();
  });

  it('leaves out what a permit from before this system does not have', async () => {
    const { element, http, settle } = open([]);
    answerCaseFile(http, { details: { timeline: [] } });
    await settle();

    expect(element.querySelector('#process-heading')).toBeNull();
    expect(element.querySelector('#trail-heading')).toBeNull();
    expect(element.querySelector('#project-heading')).not.toBeNull();
  });

  it('shows a refused signature', async () => {
    const { element, http, settle } = open([]);
    answerCaseFile(http, {
      details: {
        decision: {
          approved: false,
          decidedBy: 'oscar',
          decidedAt: '2026-06-09T10:00:00Z',
          signedBy: 'sam',
        },
      },
    });
    await settle();

    const decision = element.querySelector('[aria-labelledby=decision-heading]')?.textContent;
    expect(decision).toContain('Rejected');
    expect(decision).toContain('Signature refused by sam');
    expect(element.querySelector('pt-process-map')).toBeNull();
  });

  it('offers to try again when the case or the diagram cannot be loaded', async () => {
    const { element, fixture, http, settle } = render(CasePage, { applicationId: 'a1' });
    answerCaseFile(http);
    http.expectOne('/api/cases/a1/processes').flush(null, SERVER_ERROR);
    await settle();
    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/cases/a1/processes').flush([OVER]);
    });

    fixture.componentRef.setInput('applicationId', 'a2');
    fixture.detectChanges();
    http.expectOne('/api/cases/a2').flush(null, SERVER_ERROR);
    http.expectOne('/api/cases/a2/processes').flush([]);
    await settle();
    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();
    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/cases/a2');
    });
  });
});
