import AxeBuilder from '@axe-core/playwright';
import { Browser, expect, Page } from '@playwright/test';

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
