import AxeBuilder from '@axe-core/playwright';
import { expect, Page, test } from '@playwright/test';

/** Every demo user has the same password, see infra/keycloak/realm-paper-trail.json. */
async function signIn(page: Page, username: string) {
  await page.goto('/');
  await page.getByLabel('Username or email').fill(username);
  await page.getByRole('textbox', { name: 'Password' }).fill('demo');
  await page.getByRole('button', { name: 'Sign In' }).click();
}

test('a department reviewer signs in, sees their role, and signs out', async ({ page }) => {
  await signIn(page, 'fiona');

  await expect(page.getByRole('heading', { name: 'Welcome, Fiona Fire' })).toBeVisible();
  await expect(page.getByText('Department reviewer')).toBeVisible();
  await expect(page.getByText('dept-fire')).toBeVisible();

  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByLabel('Username or email')).toBeVisible();
});

test('reloading keeps the user signed in', async ({ page }) => {
  await signIn(page, 'sam');
  await expect(page.getByRole('heading', { name: 'Welcome, Sam Supervisor' })).toBeVisible();

  await page.reload();

  await expect(page.getByRole('heading', { name: 'Welcome, Sam Supervisor' })).toBeVisible();
});

test('the API rejects calls without a token', async ({ page }) => {
  await page.goto('/config.json');

  const status = await page.evaluate(async () => (await fetch('/api/me')).status);

  expect(status).toBe(401);
});

test('the home page has no accessibility violations or browser errors', async ({ page }) => {
  const errors: string[] = [];
  page.on('console', (message) => message.type() === 'error' && errors.push(message.text()));
  page.on('pageerror', (error) => errors.push(error.message));

  await signIn(page, 'alice');
  await expect(page.getByRole('heading', { name: 'Welcome, Alice Applicant' })).toBeVisible();

  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, help, nodes }) => `${id}: ${help} (${nodes[0].target})`)).toEqual([]);
  expect(errors).toEqual([]);
});
