import AxeBuilder from '@axe-core/playwright';
import { Browser, expect, Page } from '@playwright/test';
import { pdf } from './files';
import { createApplicant } from './test-users';

/** Every demo user has the same password, see infra/keycloak/realm-paper-trail.json. */
export async function signIn(page: Page, username: string): Promise<void> {
  await page.goto('/');
  await page.getByLabel('Username or email').fill(username);
  await page.getByRole('textbox', { name: 'Password' }).fill('demo');
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible();
}

/** Signs in with a browser session of its own, so several people can work at the same time. */
export async function openAs(browser: Browser, username: string): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await signIn(page, username);
  return page;
}

export async function expectAccessible(page: Page): Promise<void> {
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, help, nodes }) => `${id}: ${help} (${nodes[0].target})`)).toEqual([]);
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
export async function upload(page: Page, button: string, name: string, text: string): Promise<void> {
  const choosing = page.waitForEvent('filechooser');
  await page.getByRole('button', { name: button }).click();
  await (await choosing).setFiles(pdf(name, text));
}

export interface SubmittedApplication {
  applicant: Page;
  email: string;
  id: string;
  address: string;
}

/** A new applicant proves who they are, applies for a renovation with all documents, and submits. */
export async function submitApplication(
  browser: Browser,
  firstName: string,
): Promise<SubmittedApplication> {
  const username = await createApplicant(firstName);
  const address = `${Date.now()} ${firstName} Road, 10115 Riverton`;
  const applicant = await openAs(browser, username);

  await applicant.getByRole('link', { name: 'My profile' }).click();
  await fillProfile(applicant, `${firstName} ${username}`);
  await applicant.getByRole('button', { name: 'Send for verification' }).click();
  await expect(applicant.getByText('You are all set to apply for permits.')).toBeVisible();

  await applicant.goto('/applications/new');
  await applicant.getByLabel('Address of the site').fill(address);
  await applicant.getByLabel('Describe your project').fill('New balcony facing the garden.');
  await applicant.getByLabel('Estimated cost in euros').fill('30000');
  await applicant.getByRole('button', { name: 'Save and add documents' }).click();
  await upload(applicant, 'Upload proof of ownership', 'deed.pdf', 'Deed');
  await expect(applicant.getByRole('button', { name: 'deed.pdf' })).toBeVisible();
  await upload(applicant, 'Upload photos of the site', 'photos.pdf', 'Photos');
  await expect(applicant.getByRole('button', { name: 'photos.pdf' })).toBeVisible();
  await applicant.getByRole('button', { name: 'Submit application' }).click();
  await expect(applicant.getByText('A clerk is checking your documents.')).toBeVisible();

  const id = applicant.url().split('/').pop() ?? '';
  return { applicant, email: `${username}@paper-trail.example`, id, address };
}

const BACKEND = process.env['BACKEND_URL'] ?? 'http://localhost:8091';

/** Skips a waiting time: fires a timer of this case now. Needs the e2e profile of the backend. */
export async function fireTimer(applicationId: string, timerEventId: string): Promise<void> {
  const response = await fetch(`${BACKEND}/e2e/cases/${applicationId}/timers/${timerEventId}`, {
    method: 'POST',
  });
  expect(response.status, `timer ${timerEventId}`).toBe(204);
}
