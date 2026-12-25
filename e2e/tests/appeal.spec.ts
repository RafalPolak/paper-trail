import { Browser, expect, Page, test } from '@playwright/test';
import {
  acceptDocuments,
  expectAccessible,
  expectEmail,
  fireTimer,
  openAs,
  openTask,
  reject,
  SubmittedApplication,
  submitApplication,
} from './support';

const BOARD = ['paula', 'peter', 'petra', 'quinn'];

interface Rejected extends SubmittedApplication {
  carol: Page;
  oscar: Page;
}

async function getRejected(browser: Browser, name: string, reason: string): Promise<Rejected> {
  const submitted = await submitApplication(browser, name);
  const carol = await openAs(browser, 'carol');
  const oscar = await openAs(browser, 'oscar');
  await acceptDocuments(carol, submitted.address);
  await reject(oscar, submitted.address, reason);
  await expectEmail(submitted.email, 'You can do that until');
  await submitted.applicant.reload();
  return { ...submitted, carol, oscar };
}

async function appeal(applicant: Page, grounds: string): Promise<void> {
  await expect(applicant.getByText("We can't approve this project.")).toBeVisible();
  await applicant.getByLabel('Why is the decision wrong?').fill(grounds);
  await applicant.getByRole('button', { name: 'Send appeal' }).click();
  await expect(applicant.getByText('We are looking at your appeal.')).toBeVisible();
}

async function admit(clerk: Page, address: string): Promise<void> {
  await openTask(clerk, address);
  await clerk.getByRole('radio', { name: 'Yes, let a panel vote on it' }).check();
  await expectAccessible(clerk);
  await clerk.getByRole('button', { name: 'Save' }).click();
  await expect(clerk.getByText('Appeal admitted.')).toBeVisible();
}

/** Opens the inbox of a board member. Three of the four sit on the panel. */
async function findVote(browser: Browser, member: string, address: string): Promise<Page | null> {
  const page = await openAs(browser, member);
  await page.goto('/inbox');
  await expect(page.getByRole('table').or(page.getByText('No tasks on your desk'))).toBeVisible();
  const vote = page.getByRole('link', { name: address });
  if (!(await vote.isVisible())) {
    await page.close();
    return null;
  }
  await vote.click();
  return page;
}

// P5 calls P6: two members agree, so the third vote isn't needed.
test('a successful appeal ends with a permit', async ({ browser }) => {
  test.slow(); // Six people work on it, one after another.
  const reason = 'The balcony is too close to the river.';
  const { applicant, email, id, address, carol, oscar } = await getRejected(
    browser,
    'Anton',
    reason,
  );
  const grounds = 'The river is 200 metres away. Please measure it again.';

  await test.step('the applicant appeals', async () => {
    await expectAccessible(applicant);
    await appeal(applicant, grounds);
    await expectAccessible(applicant);
  });

  await test.step('a clerk admits the appeal', () => admit(carol, address));

  await test.step('two board members agree with the applicant', async () => {
    let votes = 0;
    for (const member of BOARD) {
      const page = votes < 2 ? await findVote(browser, member, address) : null;
      if (page) {
        await expect(page.getByText(grounds)).toBeVisible();
        await expect(page.getByText(reason)).toBeVisible();
        await page.getByRole('radio', { name: 'Approve the project after all' }).check();
        await page.getByLabel('Why?').fill(`I measured it myself, says ${member}.`);
        await expectAccessible(page);
        await page.getByRole('button', { name: 'Save vote' }).click();
        await expect(page.getByText('Vote saved.')).toBeVisible();
        votes += 1;
      }
    }
    expect(votes).toBe(2);
  });

  await test.step('the applicant gets the permit', async () => {
    await expectEmail(email, 'is approved');
    await applicant.reload();
    await expect(applicant.getByText('Your project is approved.')).toBeVisible();
    await expect(applicant.getByText('Approved after all')).toBeVisible();
    await expect(applicant.getByText('I measured it myself').first()).toBeVisible();
    await expectAccessible(applicant);
  });

  await test.step('staff see who voted, and the diagram of the appeal', async () => {
    await oscar.goto(`/cases/${id}`);
    await expect(oscar.getByText('Approve the project after all').first()).toBeVisible();
    await oscar.getByRole('radio', { name: 'Appeal' }).click();
    await expect(oscar.getByText('This process is over.')).toBeVisible();
    await expect(oscar.locator('.djs-shape.pt-done')).not.toHaveCount(0);
    await expectAccessible(oscar);
  });
});

test('the chair sends a case back, and the second decision is final', async ({ browser }) => {
  test.slow();
  const { applicant, email, id, address, carol, oscar } = await getRejected(
    browser,
    'Berta',
    'The costs are too low.',
  );
  await appeal(applicant, 'My brother does the work, so it costs less.');
  await admit(carol, address);

  await test.step('the panel takes too long, so the chair decides', async () => {
    await fireTimer(id, 'Event_VotingOverdue');
    const charles = await openAs(browser, 'charles');
    await openTask(charles, address);
    await charles.getByRole('radio', { name: 'Let a case officer decide again' }).check();
    await charles.getByLabel('Why?').fill('Nobody asked about the brother.');
    await expectAccessible(charles);
    await charles.getByRole('button', { name: 'Save decision' }).click();
    await expect(charles.getByText('Decision saved.')).toBeVisible();
    await expectEmail(email, 'Nobody asked about the brother.');
    await applicant.reload();
    await expect(
      applicant.getByText('A case officer decides on your application again.'),
    ).toBeVisible();
  });

  await test.step('the case officer rejects it again', async () => {
    const reason = `The brother is no electrician. Case ${id}.`;
    await reject(oscar, address, reason);
    await expectEmail(email, 'we decided again');
    await applicant.reload();
    await expect(applicant.getByText('The decision is final.')).toBeVisible();
    await expect(applicant.getByText(reason)).toBeVisible();
    await expect(applicant.getByRole('button', { name: 'Send appeal' })).toBeHidden();
    await expectAccessible(applicant);
  });
});

test('who withdraws an appeal accepts the rejection', async ({ browser }) => {
  const { applicant, email, address, carol } = await getRejected(
    browser,
    'Clara',
    'The roof is too high.',
  );
  await appeal(applicant, 'The roof of my neighbour is higher.');

  await applicant.getByRole('button', { name: 'Withdraw appeal' }).click();
  await expectAccessible(applicant);
  await applicant.getByRole('button', { name: 'Yes, withdraw the appeal' }).click();

  await expect(applicant.getByText('This project is not approved.')).toBeVisible();
  await expectEmail(email, 'you withdrew your appeal');
  await carol.goto('/inbox?tab=group');
  await expect(carol.getByRole('heading', { name: 'Inbox' })).toBeVisible();
  await expect(carol.getByRole('link', { name: address })).toBeHidden();
});
