import { randomUUID } from 'node:crypto';
import AxeBuilder from '@axe-core/playwright';
import { Browser, BrowserContextOptions, expect, Page } from '@playwright/test';
import { pdf } from './files';
import { createApplicant, DEMO_PASSWORD } from './test-users';

/** Signs in through Keycloak, like a real user. */
export async function signIn(page: Page, username: string): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Username or email').fill(username);
  await page.getByRole('textbox', { name: 'Password' }).fill(DEMO_PASSWORD);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible();
}

/** Signs in with a browser session of its own, so several people can work at the same time. */
export async function openAs(
  browser: Browser,
  username: string,
  options: BrowserContextOptions = {},
): Promise<Page> {
  const context = await browser.newContext(options);
  const page = await context.newPage();
  await signIn(page, username);
  return page;
}

/** Fails with a list of everything on this page that people with disabilities can't use. */
export async function expectAccessible(page: Page): Promise<void> {
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, help, nodes }) => `${id}: ${help} (${nodes[0].target})`)).toEqual(
    [],
  );
}

const MAILPIT = process.env['MAILPIT_URL'] ?? 'http://localhost:8026';

/** Waits for an email that contains this text, and returns its subject. */
export async function expectEmail(recipient: string, text: string): Promise<string> {
  const query = encodeURIComponent(`to:${recipient} "${text}"`);
  let subject = '';
  await expect
    .poll(
      async () => {
        const response = await fetch(`${MAILPIT}/api/v1/search?query=${query}`);
        const { messages } = (await response.json()) as { messages: { Subject: string }[] };
        subject = messages[0]?.Subject ?? '';
        return messages.length;
      },
      { message: `email to ${recipient}`, timeout: 30_000 },
    )
    .toBe(1);
  return subject;
}

/** Fills the form on the profile page. Another name than in the account needs a manual check. */
export async function fillProfile(page: Page, fullName: string): Promise<void> {
  await page.getByLabel('Full name').fill(fullName);
  await page.getByLabel('Date of birth').fill('1988-04-12');
  await page.getByLabel('Street and number').fill('12 Mill Lane');
  await page.getByLabel('Postal code').fill('10115');
  await page.getByLabel('City').fill('Riverton');
  await page.getByLabel('Document number').fill(`ID-${Date.now()}`);
}

/** Claims the task with this title from the group inbox. */
export async function openTask(clerk: Page, title: string): Promise<void> {
  await clerk.goto('/inbox?tab=group');
  await clerk.getByRole('link', { name: title }).click();
  await clerk.getByRole('button', { name: 'Claim task' }).click();
}

/** Uploads a small PDF. */
export async function upload(
  page: Page,
  button: string,
  name: string,
  text: string,
): Promise<void> {
  const choosing = page.waitForEvent('filechooser');
  await page.getByRole('button', { name: button }).click();
  await (await choosing).setFiles(pdf(name, text));
}

/** The fee is simulated, so one click is enough. */
export async function payFee(applicant: Page): Promise<void> {
  await expect(applicant.getByText('Please pay the fee.')).toBeVisible();
  await applicant.getByRole('button', { name: /^Pay €/ }).click();
  await expect(applicant.getByText('A clerk is checking your documents.')).toBeVisible();
}

/** A clerk finds nothing wrong with the documents. */
export async function acceptDocuments(clerk: Page, address: string): Promise<void> {
  await openTask(clerk, address);
  await clerk.getByRole('button', { name: 'Accept documents' }).click();
  await expect(clerk.getByText('Documents accepted.')).toBeVisible();
}

/** The next morning, as a date field wants it. */
export function tomorrowMorning(): string {
  const day = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
  return `${day}T09:30`;
}

/** Schedules a visit and makes it right away. Everything is fine. */
export async function passInspection(inspector: Page, id: string, address: string): Promise<void> {
  await openTask(inspector, address);
  await inspector.getByLabel('Date and time').fill(tomorrowMorning());
  await inspector.getByRole('button', { name: 'Schedule visit' }).click();
  await expect(inspector.getByText('Visit scheduled.')).toBeVisible();
  await fireTimer(id, 'Event_VisitTime');
  await inspector.goto('/inbox');
  await inspector.getByRole('link', { name: address }).click();
  await inspector.getByLabel('What did you find?').fill('Everything is as planned.');
  await inspector.getByRole('radio', { name: 'Everything is fine' }).check();
  await inspector.getByRole('button', { name: 'Save findings' }).click();
  await expect(inspector.getByText('Findings saved.')).toBeVisible();
}

/** Writes the review of a department. */
export async function recommendApproval(reviewer: Page, address: string): Promise<void> {
  await openTask(reviewer, address);
  await reviewer.getByLabel('What should the case officer know?').fill('We have no objections.');
  await reviewer.getByRole('radio', { name: 'Approve the project' }).check();
  await expectAccessible(reviewer);
  await reviewer.getByRole('button', { name: 'Save review' }).click();
  await expect(reviewer.getByText('Review saved.')).toBeVisible();
}

/** A case officer rejects an application that is ready to decide. */
export async function reject(officer: Page, address: string, reason: string): Promise<void> {
  await openTask(officer, address);
  await officer.getByRole('radio', { name: 'No, reject it' }).check();
  await officer.getByLabel('Why?').fill(reason);
  await officer.getByRole('button', { name: 'Save decision' }).click();
  await expect(officer.getByText('We are emailing the reason to the applicant.')).toBeVisible();
}

/** An application on its way, and the browser window of the person behind it. */
export interface SubmittedApplication {
  applicant: Page;
  email: string;
  id: string;
  address: string;
}

/** The risk of a project decides who has a say, see processes/dmn/application-classification.dmn. */
export interface Project {
  /** In euros. Above 250,000, a project is risky. */
  cost?: string;
  /** Needs an inspection and the environment department. */
  inFloodZone?: boolean;
}

/** A new applicant proves who they are, applies for a renovation with all documents, submits and pays. */
export async function submitApplication(
  browser: Browser,
  firstName: string,
  { cost = '30000', inFloodZone = false }: Project = {},
): Promise<SubmittedApplication> {
  const username = await createApplicant(firstName);
  const address = `${randomUUID().slice(0, 8)} ${firstName} Road, 10115 Riverton`;
  const applicant = await openAs(browser, username);

  await applicant.getByRole('link', { name: 'My profile' }).click();
  await fillProfile(applicant, `${firstName} ${username}`);
  await applicant.getByRole('button', { name: 'Send for verification' }).click();
  await expect(applicant.getByText('You are all set to apply for permits.')).toBeVisible();

  await applicant.goto('/applications/new');
  await applicant.getByLabel('Address of the site').fill(address);
  await applicant.getByLabel('Describe your project').fill('New balcony facing the garden.');
  await applicant.getByLabel('Estimated cost in euros').fill(cost);
  if (inFloodZone) {
    await applicant.getByLabel('The site is in the flood zone').check();
  }
  await applicant.getByRole('button', { name: 'Save and add documents' }).click();
  await upload(applicant, 'Upload proof of ownership', 'deed.pdf', 'Deed');
  await expect(applicant.getByRole('button', { name: 'deed.pdf' })).toBeVisible();
  await upload(applicant, 'Upload photos of the site', 'photos.pdf', 'Photos');
  await expect(applicant.getByRole('button', { name: 'photos.pdf' })).toBeVisible();
  await applicant.getByRole('button', { name: 'Submit application' }).click();
  await payFee(applicant);

  const id = applicant.url().split('/').pop() ?? '';
  return { applicant, email: `${username}@paper-trail.example`, id, address };
}

const BACKEND = process.env['BACKEND_URL'] ?? 'http://localhost:8091';

/** Makes a background step that keeps failing give up at once, instead of after some minutes. */
export async function useUpAttempts(caseId: string): Promise<void> {
  const response = await fetch(`${BACKEND}/e2e/cases/${caseId}/attempts`, { method: 'POST' });
  expect(response.status, 'attempts').toBe(204);
}

/** Moves the end of a permit, which would take three years otherwise. */
export async function letPermitExpireIn(days: number, applicationId: string): Promise<void> {
  const date = new Date(Date.now() + days * 24 * 60 * 60 * 1000).toISOString().slice(0, 10);
  const response = await fetch(`${BACKEND}/e2e/permits/${applicationId}/expiry?date=${date}`, {
    method: 'PUT',
  });
  expect(response.status, 'end of the permit').toBe(204);
}

/** Skips a waiting time: fires a timer of this case now. Needs the e2e profile of the backend. */
export async function fireTimer(applicationId: string, timerEventId: string): Promise<void> {
  const response = await fetch(`${BACKEND}/e2e/cases/${applicationId}/timers/${timerEventId}`, {
    method: 'POST',
  });
  expect(response.status, `timer ${timerEventId}`).toBe(204);
}
