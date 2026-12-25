import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { TaskClaim, TaskContext } from '../../../api/models';
import { answerCaseFile, PROJECT } from '../../../shared/case-file.testing';
import { render } from '../../../shared/render.testing';
import { TASK_FORMS } from '../task-forms';
import { TaskPage } from '../task-page';

const CASE = { applicationId: 'a1', applicantName: 'Alice Applicant', data: PROJECT };

/** Opens a task with the case file next to it. */
async function open(context: TaskContext, claim: TaskClaim = 'MINE') {
  const page = render(TaskPage, { taskId: 'task-1' });
  vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  page.http.expectOne('/api/tasks/task-1').flush({
    task: {
      id: 'task-1',
      name: 'Some task',
      formKey: context.formKey,
      reference: 'PT-2026-000001',
      title: '12 Mill Lane',
      createdAt: '2026-06-01T10:00:00Z',
      claim,
      highPriority: false,
    },
    context,
    releasable: true,
  });
  await TASK_FORMS[context.formKey]();
  // The form asks for the case file as soon as it is there.
  await vi.waitFor(() => {
    page.fixture.detectChanges();
    answerCaseFile(page.http);
  });
  await page.settle();

  const { element, fixture, http } = page;
  return {
    ...page,
    choose(value: string) {
      element.querySelector<HTMLInputElement>(`input[value=${value}]`)?.click();
      fixture.detectChanges();
    },
    fill(text: string) {
      page.write('textarea', text);
      fixture.detectChanges();
    },
    save() {
      page.send();
      return http.match('/api/tasks/task-1/completion').map((request) => {
        request.flush(null);
        return request.request.body as unknown;
      });
    },
    confirmation: () =>
      vi.waitFor(() => {
        const message = document.querySelector('mat-snack-bar-container')?.textContent;
        expect(message).toBeTruthy();
        return message;
      }),
    button: () => element.querySelector<HTMLButtonElement>('button[type=submit]'),
  };
}

afterEach(() =>
  document.querySelectorAll('mat-snack-bar-container').forEach((bar) => bar.remove()),
);

describe('DepartmentalReview', () => {
  const REVIEW: TaskContext = { formKey: 'pt:departmental-review', ...CASE, department: 'FIRE' };

  it('needs a recommendation and says why', async () => {
    const { button, choose, element, fill, save } = await open(REVIEW);
    expect(element.textContent).toContain('Your view for fire safety');
    expect(element.querySelector('pt-case-file')).not.toBeNull();
    expect(button()?.disabled).toBe(true);

    choose('REJECT');
    expect(save()).toEqual([]);
    fill('  There is only one exit.  ');

    expect(save()).toEqual([
      {
        formKey: 'pt:departmental-review',
        recommendation: 'REJECT',
        comments: 'There is only one exit.',
      },
    ]);
  });
});

describe('DecideApplication', () => {
  const DECISION: TaskContext = {
    formKey: 'pt:decide-application',
    ...CASE,
    riskLevel: 'HIGH',
    approvalNeedsSignature: true,
  };

  it('approves without a message, and mentions the second signature', async () => {
    const { choose, confirmation, element, save } = await open(DECISION);
    expect(element.querySelector('pt-project-facts')?.textContent).toContain('High');
    expect(element.textContent).not.toContain('a supervisor has to sign');

    choose('approve');
    expect(element.textContent).toContain('a supervisor has to sign');

    expect(save()).toEqual([{ formKey: 'pt:decide-application', approved: true }]);
    expect(await confirmation()).toContain('A supervisor has to sign it.');
  });

  it('approves simple projects right away', async () => {
    const { choose, confirmation, element, fill, save } = await open({
      ...DECISION,
      approvalNeedsSignature: false,
    });

    choose('approve');
    fill('Keep the old trees.');
    expect(element.textContent).not.toContain('a supervisor has to sign');

    expect(save()).toEqual([
      { formKey: 'pt:decide-application', approved: true, reason: 'Keep the old trees.' },
    ]);
    expect(await confirmation()).toContain('We are sending the permit.');
  });

  it('rejects only with a reason', async () => {
    const { choose, confirmation, fill, save } = await open(DECISION);

    choose('reject');
    expect(save()).toEqual([]);
    choose('approve');
    choose('reject');
    fill('The costs are too low.');

    expect(save()).toEqual([
      { formKey: 'pt:decide-application', approved: false, reason: 'The costs are too low.' },
    ]);
    expect(await confirmation()).toContain('Rejected.');
  });
});

describe('SupervisorSignoff', () => {
  const APPROVAL: TaskContext = {
    formKey: 'pt:supervisor-signoff',
    ...CASE,
    decidedBy: 'oscar',
    reason: 'Solid plans.',
  };

  it('signs an approval', async () => {
    const { choose, confirmation, element, save } = await open(APPROVAL);
    expect(element.textContent).toContain('oscar approved this project');
    expect(element.textContent).toContain('Solid plans.');

    choose('sign');
    expect(element.querySelector('textarea')).toBeNull();

    expect(save()).toEqual([{ formKey: 'pt:supervisor-signoff', approved: true }]);
    expect(await confirmation()).toContain('Signed.');
  });

  it('refuses only with a reason', async () => {
    const { choose, confirmation, fill, save } = await open({ ...APPROVAL, reason: undefined });

    choose('refuse');
    expect(save()).toEqual([]);
    fill('The wall is too thin.');

    expect(save()).toEqual([
      { formKey: 'pt:supervisor-signoff', approved: false, reason: 'The wall is too thin.' },
    ]);
    expect(await confirmation()).toContain('Rejected.');
  });
});

describe('ReviewOverdueCase', () => {
  it('asks what happens next', async () => {
    const { element, fill, save } = await open({
      formKey: 'pt:review-overdue-case',
      ...CASE,
      status: 'AWAITING_INSPECTION',
      createdAt: '2026-04-01T10:00:00Z',
    });
    expect(element.textContent).toContain('It started on 1 Apr 2026');
    expect(element.textContent).toContain('inspection.');

    expect(save()).toEqual([]);
    fill('The inspector was ill.');

    expect(save()).toEqual([{ formKey: 'pt:review-overdue-case', note: 'The inspector was ill.' }]);
  });
});

describe('AssessMoratorium', () => {
  const MORATORIUM: TaskContext = {
    formKey: 'pt:assess-moratorium',
    ...CASE,
    reason: 'The dam upstream is damaged.',
    declaredAt: '2026-06-01T10:00:00Z',
  };

  it.each([
    ['affected', true],
    ['not-affected', false],
  ])('records that a project is %s', async (choice, affected) => {
    const { choose, element, fill, save } = await open(MORATORIUM);
    expect(element.textContent).toContain('The dam upstream is damaged.');

    choose(choice);
    expect(save()).toEqual([]);
    fill('I checked the map.');

    expect(save()).toEqual([
      { formKey: 'pt:assess-moratorium', affected, note: 'I checked the map.' },
    ]);
  });
});

const APPEAL = {
  ...CASE,
  grounds: 'The river is 200 metres away.',
  rejectionReason: 'Too close to the river.',
};

describe('AppealAdmissibility', () => {
  const CHECK: TaskContext = {
    formKey: 'pt:appeal-admissibility',
    ...APPEAL,
    filedAt: '2026-06-10T10:00:00Z',
    rejectedAt: '2026-06-09T10:00:00Z',
  };

  it('admits an appeal without asking for a reason', async () => {
    const { choose, confirmation, element, save } = await open(CHECK);
    expect(element.textContent).toContain('200 metres');
    expect(element.textContent).toContain('Too close to the river.');

    choose('admit');
    expect(element.querySelector('textarea')).toBeNull();

    expect(save()).toEqual([{ formKey: 'pt:appeal-admissibility', admissible: true }]);
    expect(await confirmation()).toContain('Appeal admitted.');
  });

  it('refuses only with a reason', async () => {
    const { choose, confirmation, fill, save } = await open(CHECK);

    choose('refuse');
    expect(save()).toEqual([]);
    fill('This is about another house.');

    expect(save()).toEqual([
      {
        formKey: 'pt:appeal-admissibility',
        admissible: false,
        reason: 'This is about another house.',
      },
    ]);
    expect(await confirmation()).toContain('Appeal refused.');
  });
});

describe('PanelVote', () => {
  it('takes a vote with a reason', async () => {
    const { button, choose, element, fill, save } = await open({
      formKey: 'pt:panel-vote',
      ...APPEAL,
    });
    expect(element.textContent).toContain('Nobody sees your vote before that.');
    expect(button()?.disabled).toBe(true);

    choose('REMAND');
    expect(save()).toEqual([]);
    fill('Somebody should measure it.');

    expect(save()).toEqual([
      { formKey: 'pt:panel-vote', vote: 'REMAND', reason: 'Somebody should measure it.' },
    ]);
  });
});

describe('ChairDecision', () => {
  const DECISION: TaskContext = { formKey: 'pt:chair-decision', ...APPEAL, votes: [] };

  it('shows the votes that arrived in time', async () => {
    const { choose, confirmation, element, fill, save } = await open({
      ...DECISION,
      votes: [
        {
          member: 'paula',
          vote: 'DISMISS',
          reason: 'The map is right.',
          castAt: '2026-06-11T10:00:00Z',
        },
      ],
    });
    expect(element.querySelector('pt-vote-list')?.textContent).toContain('paula: Keep the');

    choose('UPHOLD');
    fill('The plans convinced me.');

    expect(save()).toEqual([
      { formKey: 'pt:chair-decision', vote: 'UPHOLD', reason: 'The plans convinced me.' },
    ]);
    expect(await confirmation()).toContain('Decision saved.');
  });

  it('says nothing about votes when there are none', async () => {
    const { element } = await open(DECISION);

    expect(element.querySelector('pt-vote-list')).toBeNull();
  });
});

it.each<[string, TaskContext]>([
  ['write a review', { formKey: 'pt:departmental-review', ...CASE, department: 'HERITAGE' }],
  ['decide', { formKey: 'pt:chair-decision', ...APPEAL, votes: [] }],
  [
    'check the appeal',
    {
      formKey: 'pt:appeal-admissibility',
      ...APPEAL,
      filedAt: '2026-06-10T10:00:00Z',
      rejectedAt: '2026-06-09T10:00:00Z',
    },
  ],
  ['decide', { formKey: 'pt:decide-application', ...CASE, approvalNeedsSignature: false }],
  ['sign', { formKey: 'pt:supervisor-signoff', ...CASE, decidedBy: 'oscar' }],
  [
    'write a note',
    {
      formKey: 'pt:review-overdue-case',
      ...CASE,
      status: 'IN_REVIEW',
      createdAt: '2026-04-01T10:00:00Z',
    },
  ],
  [
    'assess the case',
    {
      formKey: 'pt:assess-moratorium',
      ...CASE,
      reason: 'The dam is damaged.',
      declaredAt: '2026-06-01T10:00:00Z',
    },
  ],
])('nobody can %s before claiming the task', async (purpose, context) => {
  const { button, element } = await open(context, 'OPEN');

  expect(element.querySelector('form')?.textContent).toContain(`Claim the task to ${purpose}.`);
  expect(element.querySelector('textarea')?.disabled ?? true).toBe(true);
  expect(button()?.disabled).toBe(true);
});
