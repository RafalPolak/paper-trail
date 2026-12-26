import { TestBed } from '@angular/core/testing';
import { Incident, ProcessSummary, ProcessView } from '../../api/models';
import { render, SERVER_ERROR } from '../../shared/render.testing';
import { DIAGRAM_VIEWER } from '../cases/process-map';
import { MonitoredCase } from './monitored-case';
import { ProcessInstances } from './process-instances';
import { ProcessList } from './process-list';

const PROCESSES: ProcessSummary[] = [
  { key: 'pt-document-check', name: 'Document check', running: 3, stuck: 1 },
  { key: 'pt-enquiry', name: 'General enquiry', running: 0, stuck: 0 },
];
const INCIDENT: Incident = {
  id: 'i1',
  processName: 'Document check',
  step: 'Task_RemindClerks',
  stepName: 'Remind clerks',
  businessKey: 'c1',
  caseName: 'PT-2026-000001',
  message: 'mail server down',
  occurredAt: '2026-06-01T10:00:00Z',
};
const VIEW: ProcessView = {
  name: 'Document check',
  over: false,
  diagram: '<check/>',
  activeSteps: [],
  completedSteps: [],
  failedSteps: [],
};

const buttonIn = (element: HTMLElement, label: string) =>
  [...element.querySelectorAll('button')].find((b) => b.textContent?.trim() === label);

describe('ProcessList', () => {
  function open(incidents: Incident[]) {
    const page = render(ProcessList);
    const answer = (open = incidents) => {
      page.http.expectOne('/api/admin/processes').flush(PROCESSES);
      page.http.expectOne({ url: '/api/admin/incidents', method: 'GET' }).flush(open);
    };
    answer();
    return { ...page, answer };
  }

  it('shows what every process is doing', async () => {
    const { element, settle } = open([]);
    await settle();

    expect(element.textContent).toContain('Everything runs as it should.');
    const [check, enquiry] = element.querySelectorAll('tbody tr');
    expect(check.querySelector('a')?.getAttribute('href')).toBe(
      '/admin/processes/pt-document-check',
    );
    expect(check.textContent).toContain('1 stuck');
    expect(enquiry.querySelector('pt-status-chip')).toBeNull();
  });

  it('runs a stuck step again', async () => {
    const { answer, element, fixture, http, settle } = open([INCIDENT]);
    await settle();
    const incident = element.querySelector('pt-incident-list li');
    expect(incident?.textContent).toContain('Remind clerks');
    expect(incident?.textContent).toContain('mail server down');
    expect(incident?.querySelector('a')?.getAttribute('href')).toBe('/admin/cases/c1');

    buttonIn(element, 'Run again')?.click();
    http.expectOne({ url: '/api/admin/incidents/i1/retry', method: 'POST' }).flush(null);
    await vi.waitFor(() => {
      fixture.detectChanges();
      answer([]);
    });
    await settle();

    expect(element.querySelector('pt-incident-list')).toBeNull();
  });

  it('says when a colleague was faster, and copes without a case', async () => {
    const { answer, element, fixture, http, settle } = open([
      { ...INCIDENT, caseName: undefined },
      { ...INCIDENT, id: 'i2', caseName: undefined, businessKey: undefined },
    ]);
    await settle();
    const [unnamed, unknown] = element.querySelectorAll('pt-incident-list li');
    expect(unnamed.querySelector('a')?.textContent).toBe('Open the case');
    expect(unknown.querySelector('a')).toBeNull();

    buttonIn(element, 'Run again')?.click();
    http
      .expectOne('/api/admin/incidents/i1/retry')
      .flush('{"code": "INCIDENT_NOT_FOUND", "detail": "Someone may have solved it."}', {
        status: 404,
        statusText: 'Not Found',
      });
    await vi.waitFor(() => {
      fixture.detectChanges();
      answer([INCIDENT]);
    });
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('may have solved it');
  });

  it('offers to try again after a failure, and refreshes on its own', async () => {
    const { element, fixture, http, settle } = render(ProcessList);
    expect(element.querySelector('.skeleton')).not.toBeNull();
    http.expectOne('/api/admin/processes').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/admin/processes');
    });
  });
});

describe('ProcessInstances', () => {
  const instances = (key: string) => `/api/admin/processes/${key}/instances?size=100`;

  it('lists the cases of a process', async () => {
    const { element, http, settle } = render(ProcessInstances, {
      processKey: 'pt-document-check',
    });
    http.expectOne('/api/admin/processes').flush(PROCESSES);
    http.expectOne(instances('pt-document-check')).flush({
      items: [
        { businessKey: 'c1', caseName: 'PT-1', startedAt: '2026-06-01T10:00:00Z', stuck: true },
        { businessKey: 'c2', startedAt: '2026-06-01T10:00:00Z', stuck: false },
        { startedAt: '2026-06-01T10:00:00Z', stuck: false },
      ],
      total: 7,
    });
    await settle();

    expect(element.querySelector('h1')?.textContent).toBe('Document check');
    const [named, unnamed, without] = element.querySelectorAll('li');
    expect(named.querySelector('a')?.getAttribute('href')).toBe('/admin/cases/c1');
    expect(named.textContent).toContain('PT-1');
    expect(named.querySelector('.bad')?.textContent).toBe('Stuck');
    expect(unnamed.querySelector('a')?.textContent).toContain('c2');
    expect(without.textContent).toContain('Without a case');
    expect(element.textContent).toContain('Showing the newest 3 of 7.');
  });

  it('says when a process is idle, even one it does not know', async () => {
    const { element, http, settle } = render(ProcessInstances, { processKey: 'other' });
    http.expectOne('/api/admin/processes').flush(PROCESSES);
    http.expectOne(instances('other')).flush({ items: [], total: 0 });
    await settle();

    expect(element.querySelector('h1')?.textContent).toBe('other');
    expect(element.querySelector('.empty')?.textContent).toContain("isn't running");
  });

  it('offers to try again after a failure', async () => {
    const { element, fixture, http, settle } = render(ProcessInstances, { processKey: 'other' });
    http.expectOne('/api/admin/processes').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/admin/processes');
    });
  });
});

describe('MonitoredCase', () => {
  beforeEach(() => {
    TestBed.overrideProvider(DIAGRAM_VIEWER, { useValue: () => new Promise(() => undefined) });
  });

  it('shows the diagrams and only the incidents of this case', async () => {
    const { answer, element, fixture, http, settle } = open('PT-2026-000001', [VIEW]);
    await settle();
    expect(element.querySelector('h1')?.textContent).toBe('PT-2026-000001');
    expect(element.querySelectorAll('pt-incident-list li').length).toBe(1);
    expect(element.querySelector('pt-incident-list a')).toBeNull();
    expect(element.querySelector('pt-process-map')).not.toBeNull();

    buttonIn(element, 'Run again')?.click();
    http.expectOne('/api/admin/incidents/i1/retry').flush(null);

    await vi.waitFor(() => {
      fixture.detectChanges();
      answer();
    });
  });

  it('says when there is nothing to see', async () => {
    const { element, settle } = open(undefined, []);
    await settle();

    expect(element.querySelector('h1')?.textContent).toBe('Case');
    expect(element.textContent).toContain('There are no processes behind this case.');
  });

  it('offers to try again after a failure', async () => {
    const { element, fixture, http, settle } = render(MonitoredCase, { businessKey: 'c1' });
    http.expectOne('/api/admin/cases/c1').flush(null, SERVER_ERROR);
    await settle();

    element.querySelector<HTMLButtonElement>('[role=alert] button')?.click();

    await vi.waitFor(() => {
      fixture.detectChanges();
      http.expectOne('/api/admin/cases/c1');
    });
  });

  function open(caseName: string | undefined, processes: ProcessView[]) {
    const page = render(MonitoredCase, { businessKey: 'c1' });
    const answer = () => {
      page.http.expectOne('/api/admin/cases/c1').flush({ caseName, processes });
      page.http
        .expectOne({ url: '/api/admin/incidents', method: 'GET' })
        .flush([INCIDENT, { ...INCIDENT, id: 'i2', businessKey: 'c2' }]);
    };
    answer();
    return { ...page, answer };
  }
});
