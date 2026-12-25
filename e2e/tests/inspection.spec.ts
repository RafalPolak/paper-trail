import { expect, Page, test } from '@playwright/test';
import {
  expectAccessible,
  expectEmail,
  fireTimer,
  openAs,
  openTask,
  submitApplication,
} from './support';

function tomorrowMorning(): string {
  const day = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
  return `${day}T09:30`;
}

async function acceptDocuments(clerk: Page, address: string): Promise<void> {
  await openTask(clerk, address);
  await clerk.getByRole('button', { name: 'Accept documents' }).click();
  await expect(clerk.getByText('Documents accepted.')).toBeVisible();
}

async function scheduleVisit(inspector: Page, address: string): Promise<void> {
  await openTask(inspector, address);
  await inspector.getByLabel('Date and time').fill(tomorrowMorning());
  await expectAccessible(inspector);
  await inspector.getByRole('button', { name: 'Schedule visit' }).click();
  await expect(inspector.getByText('Visit scheduled.')).toBeVisible();
}

async function openVisit(inspector: Page, address: string): Promise<void> {
  await inspector.goto('/inbox');
  await inspector.getByRole('link', { name: address }).click();
}

// P4: visit, second opinion, repairs, second visit.
test('a site passes after a review by an engineer and repairs', async ({ browser }) => {
  const { applicant, email, id, address } = await submitApplication(browser, 'Greta');
  const report = `The balcony railing is loose. Case ${id}.`;
  await acceptDocuments(await openAs(browser, 'carol'), address);
  const ivan = await openAs(browser, 'ivan');

  await test.step('an inspector schedules a visit', async () => {
    await scheduleVisit(ivan, address);

    await expectEmail(email, 'an inspector comes to');
    await applicant.reload();
    await expect(applicant.getByText('Planned')).toBeVisible();
    await expectAccessible(applicant);
  });

  await test.step('the inspector finds a loose railing', async () => {
    await fireTimer(id, 'Event_VisitTime');
    await openVisit(ivan, address);
    await expect(ivan.getByRole('button', { name: 'Give back to group' })).toBeHidden();
    await ivan.getByLabel('What did you find?').fill(report);
    await ivan.getByLabel('An engineer should look at the structure').check();
    await ivan.getByRole('radio', { name: 'The applicant has to repair something' }).check();
    await expectAccessible(ivan);
    await ivan.getByRole('button', { name: 'Save findings' }).click();
    await expect(ivan.getByText('Findings saved.')).toBeVisible();
  });

  await test.step('an engineer finds the balcony itself safe', async () => {
    const erin = await openAs(browser, 'erin');
    await openTask(erin, address);
    await expect(erin.getByText(report)).toBeVisible();
    await erin.getByLabel('What is the state of the structure?').fill('The balcony itself is safe.');
    await erin.getByRole('radio', { name: 'Yes' }).check();
    await expectAccessible(erin);
    await erin.getByRole('button', { name: 'Save assessment' }).click();
    await expect(erin.getByText('Assessment saved.')).toBeVisible();
  });

  await test.step('the applicant repairs the railing', async () => {
    await expectEmail(email, report);
    await applicant.reload();
    await expect(applicant.getByText('Something has to be repaired first.')).toBeVisible();
    await expect(applicant.getByText(report)).toBeVisible();
    await expect(applicant.getByText('The balcony itself is safe.')).toBeVisible();
    await expectAccessible(applicant);
    await applicant.getByRole('button', { name: 'The repairs are done' }).click();
    await expect(applicant.getByText('An inspector visits the site.')).toBeVisible();
  });

  await test.step('the second visit passes', async () => {
    await scheduleVisit(ivan, address);
    await fireTimer(id, 'Event_VisitTime');
    await openVisit(ivan, address);
    await expect(ivan.getByText('Earlier visits')).toBeVisible();
    await ivan.getByLabel('What did you find?').fill('The railing is fixed. Everything is fine.');
    await ivan.getByRole('radio', { name: 'Everything is fine' }).check();
    await ivan.getByRole('button', { name: 'Save findings' }).click();
    await expect(ivan.getByText('Findings saved.')).toBeVisible();

    await applicant.reload();
    await expect(applicant.getByText('We have everything we need.', { exact: true })).toBeVisible();
    await expect(applicant.getByText('All fine')).toBeVisible();
  });
});

test('another team takes over when nobody schedules a visit', async ({ browser }) => {
  const { applicant, email, id, address } = await submitApplication(browser, 'Hugo');
  await acceptDocuments(await openAs(browser, 'carol'), address);

  await fireTimer(id, 'Event_ScheduleLate');
  await expectEmail(email, "haven't found a date");
  await fireTimer(id, 'Event_ScheduleDeadline');

  const sam = await openAs(browser, 'sam');
  await openTask(sam, address);
  await sam.getByRole('radio', { name: 'Team South' }).check();
  await expectAccessible(sam);
  await sam.getByRole('button', { name: 'Reassign inspection' }).click();
  await expect(sam.getByText('Inspection reassigned.')).toBeVisible();

  const irene = await openAs(browser, 'irene');
  await irene.goto('/inbox?tab=group');
  await expect(irene.getByRole('link', { name: address })).toBeVisible();
  await applicant.reload();
  await expect(applicant.getByText('We asked another team to visit')).toBeVisible();
});
