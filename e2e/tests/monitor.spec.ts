import { expect, test } from '@playwright/test';
import { expectAccessible, openAs, openTask, useUpAttempts } from './support';
import { createApplicant } from './test-users';

// An answer that can't be sent: the mail server doesn't know the address.
test('an administrator finds a stuck step and runs it again', async ({ browser }) => {
  const username = await createApplicant('Uma', 'former-provider.example');
  const subject = `Shed of ${username}`;
  const uma = await openAs(browser, username);
  await uma.goto('/enquiries/new');
  await uma.getByLabel('What is it about?').fill(subject);
  await uma.getByLabel('Your question').fill('Do I need a permit for a small shed?');
  await uma.getByRole('button', { name: 'Send question' }).click();
  await expect(uma.getByRole('heading', { name: subject })).toBeVisible();
  const id = uma.url().split('/').pop() ?? '';

  const carol = await openAs(browser, 'carol');
  await openTask(carol, subject);
  await carol.getByLabel('Your answer').fill('Small sheds need no permit.');
  await carol.getByRole('button', { name: 'Send answer' }).click();
  await expect(carol.getByText('Answer saved.')).toBeVisible();
  await useUpAttempts(id);

  const adam = await openAs(browser, 'adam');
  const incident = adam.getByRole('listitem').filter({ has: adam.locator(`a[href$="${id}"]`) });
  await expect(incident.getByText(`The mail server doesn't accept ${username}`)).toBeVisible();
  await expectAccessible(adam);

  await adam.getByRole('link', { name: 'General enquiry' }).click();
  await expect(adam.getByRole('heading', { name: 'General enquiry' })).toBeVisible();
  await adam.locator(`a[href$="${id}"]`).click();
  await expect(adam.getByRole('heading', { name: /^EN-/ })).toBeVisible();
  await expect(adam.locator('.djs-shape.pt-stuck')).not.toHaveCount(0);
  await expect(adam.getByText('Stuck: Send answer')).toBeVisible();
  await expectAccessible(adam);

  // It will fail again, because the address is still wrong. But it runs.
  await adam.getByRole('button', { name: /^Run again/ }).click();
  await expect(adam.getByRole('button', { name: /^Run again/ })).toBeHidden();
});
