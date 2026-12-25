import { expect, test } from '@playwright/test';
import {
  acceptDocuments,
  expectAccessible,
  expectEmail,
  fireTimer,
  openAs,
  openTask,
  passInspection,
  recommendApproval,
  submitApplication,
} from './support';

// P5 from start to end, for a project that needs everybody.
test('a risky project gets its permit after a second signature', async ({ browser }) => {
  test.slow(); // Six people work on it, one after another.
  const { applicant, email, id, address } = await submitApplication(browser, 'Paul', {
    cost: '300000',
  });
  await acceptDocuments(await openAs(browser, 'carol'), address);
  const oscar = await openAs(browser, 'oscar');
  const sam = await openAs(browser, 'sam');

  await test.step('staff see in the diagram where the case is', async () => {
    await oscar.getByRole('link', { name: 'Cases' }).click();
    await expectAccessible(oscar);
    await oscar.getByRole('link', { name: address }).click();
    await expect(oscar.getByText('Now: Schedule visit')).toBeVisible();
    await expect(oscar.locator('.djs-shape.pt-running')).not.toHaveCount(0);
    await expectAccessible(oscar);

    await oscar.getByRole('radio', { name: 'Permit application' }).click();
    await expect(oscar.getByText('Now: Departmental review, Site inspection')).toBeVisible();
    await expect(oscar.locator('.djs-shape.pt-done')).not.toHaveCount(0);
  });

  await test.step('a supervisor looks into the delay', async () => {
    await fireTimer(id, 'Event_CaseOverdue');
    await openTask(sam, address);
    await sam.getByLabel(/^Why does it take so long/).fill('The fire department is busy.');
    await expectAccessible(sam);
    await sam.getByRole('button', { name: 'Save note' }).click();
    await expect(sam.getByText('Note saved.')).toBeVisible();
  });

  await test.step('the fire department and an inspector agree', async () => {
    await recommendApproval(await openAs(browser, 'fiona'), address);
    await passInspection(await openAs(browser, 'ivan'), id, address);
  });

  await test.step('a case officer approves, but the applicant does not know yet', async () => {
    await openTask(oscar, address);
    await expect(oscar.getByText('We have no objections.')).toBeVisible();
    await expect(oscar.getByText('The fire department is busy.')).toBeVisible();
    await expect(oscar.getByText('Everything is as planned.')).toBeVisible();
    await oscar.getByRole('radio', { name: 'Yes, approve it' }).check();
    await oscar.getByLabel('Message to the applicant').fill('Please keep the old trees.');
    await expect(oscar.getByText('a supervisor has to sign your approval')).toBeVisible();
    await expectAccessible(oscar);
    await oscar.getByRole('button', { name: 'Save decision' }).click();
    await expect(oscar.getByText('A supervisor has to sign it.')).toBeVisible();

    await applicant.reload();
    await expect(applicant.getByText('We have everything we need.', { exact: true })).toBeVisible();
    await expect(applicant.getByText('Please keep the old trees.')).toBeHidden();
  });

  await test.step('a supervisor signs', async () => {
    await openTask(sam, address);
    await expect(sam.getByText('oscar approved this project')).toBeVisible();
    await sam.getByRole('radio', { name: 'Yes, sign it' }).check();
    await expectAccessible(sam);
    await sam.getByRole('button', { name: 'Save', exact: true }).click();
    await expect(sam.getByText('We are sending the permit.')).toBeVisible();
  });

  await test.step('the applicant gets the permit', async () => {
    await applicant.reload();
    await expect(applicant.getByText('Your project is approved.')).toBeVisible();
    await expect(applicant.getByText('Please keep the old trees.')).toBeVisible();
    await expectAccessible(applicant);
    const number = await applicant.getByText(/^BP-\d{4}-\d{6}$/).innerText();
    await expectEmail(email, number);

    await oscar.goto(`/cases/${id}`);
    await expect(oscar.getByText('Signed by sam')).toBeVisible();
    await expect(oscar.getByText('This process is over.')).toBeVisible();
    await expectAccessible(oscar);
  });
});

test('who withdraws gets the fee back', async ({ browser }) => {
  const { applicant, email, address } = await submitApplication(browser, 'Wilma');

  await applicant.getByRole('button', { name: 'Withdraw application' }).click();
  await expectAccessible(applicant);
  await applicant.getByRole('button', { name: 'Yes, withdraw it' }).click();
  await expect(applicant.getByText('You withdrew this application.')).toBeVisible();

  await expectEmail(email, 'you get it back');
  await applicant.reload();
  await expect(applicant.getByText('We returned your fee')).toBeVisible();
  const carol = await openAs(browser, 'carol');
  await carol.goto('/inbox?tab=group');
  await expect(carol.getByRole('heading', { name: 'Inbox' })).toBeVisible();
  await expect(carol.getByRole('link', { name: address })).toBeHidden();
});

test('a rejection explains itself', async ({ browser }) => {
  const { applicant, email, address } = await submitApplication(browser, 'Rita');
  const reason = `The balcony is too close to the neighbours of ${address}.`;
  await acceptDocuments(await openAs(browser, 'carol'), address);
  const oscar = await openAs(browser, 'oscar');

  await openTask(oscar, address);
  await oscar.getByRole('radio', { name: 'No, reject it' }).check();
  await oscar.getByRole('button', { name: 'Save decision' }).click();
  await expect(oscar.getByText('Write at least 10 characters.')).toBeVisible();
  await oscar.getByLabel('Why?').fill(reason);
  await oscar.getByRole('button', { name: 'Save decision' }).click();
  await expect(oscar.getByText('We are emailing the reason to the applicant.')).toBeVisible();

  await expectEmail(email, reason);
  await applicant.reload();
  await expect(applicant.getByText("We can't approve this project.")).toBeVisible();
  await expect(applicant.getByText(reason)).toBeVisible();
  await expect(applicant.getByText('Do you disagree?')).toBeVisible();
});
