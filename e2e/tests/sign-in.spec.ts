import { expect, test } from '@playwright/test';
import { signIn } from './support';

test('staff land in their inbox and can sign out', async ({ page }) => {
  await signIn(page, 'fiona');

  await expect(page.getByRole('heading', { name: 'Inbox' })).toBeVisible();
  await expect(page.getByText('Fiona Fire')).toBeVisible();

  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByLabel('Username or email')).toBeVisible();
});

test('administrators land where they look after the system', async ({ page }) => {
  await signIn(page, 'adam');

  await expect(page.getByRole('heading', { name: 'Renewal reminders' })).toBeVisible();
  await expect(page.getByText('Adam Admin')).toBeVisible();
});

test('reloading keeps the user signed in', async ({ page }) => {
  await signIn(page, 'sam');

  await page.reload();

  await expect(page.getByText('Sam Supervisor')).toBeVisible();
});

test('the API rejects calls without a token', async ({ page }) => {
  await page.goto('/config.json');

  const status = await page.evaluate(async () => (await fetch('/api/me')).status);

  expect(status).toBe(401);
});
