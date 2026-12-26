import { expect, test } from '@playwright/test';
import { expectAccessible, expectEmail, openAs, openTask } from './support';

// P7: the demo data has two old permits that expire soon, and the email address of one holder is
// gone. Everybody is reminded only once, so this works once per database.
test('holders hear about the end of their permits, by email or from a clerk', async ({
  browser,
}) => {
  const site = '3 Harbour Street, 10117 Riverton';
  const adam = await openAs(browser, 'adam');

  await test.step('an administrator starts a search', async () => {
    await adam.getByRole('link', { name: 'Renewals' }).click();
    await expect(adam.getByText('No search yet.')).toBeVisible();
    await expectAccessible(adam);
    await adam.getByRole('button', { name: 'Search now' }).click();
    await expect(adam.getByText('2 permits expire soon. We are still informing')).toBeVisible();
    await expectAccessible(adam);
  });

  await test.step('one holder gets an email', async () => {
    const subject = await expectEmail('alice@paper-trail.example', 'please apply for a new permit');
    expect(subject).toMatch(/^Your permit BP-\d{4}-\d{6} expires soon$/);
    const alice = await openAs(browser, 'alice');
    await alice.goto('/applications');
    await alice.getByRole('link', { name: '4 Orchard Way' }).click();
    await expect(alice.getByText('We reminded you that your permit expires soon')).toBeVisible();
    await expectAccessible(alice);
  });

  await test.step('a clerk writes to the other one', async () => {
    const carol = await openAs(browser, 'carol');
    await openTask(carol, site);
    await expect(carol.getByText('bob@former-provider.example')).toBeVisible();
    await expect(carol.getByText('3 Harbour Street, 10117 Riverton').last()).toBeVisible();
    await carol.getByRole('radio', { name: 'Yes, they know about it now' }).check();
    await carol.getByLabel('How did you try it?').fill('I sent a letter, and Bob called back.');
    await expectAccessible(carol);
    await carol.getByRole('button', { name: 'Save result' }).click();
    await expect(carol.getByText('Result saved.')).toBeVisible();

    await carol.goto('/cases?closed=true');
    await carol.getByRole('link', { name: site }).click();
    await expect(carol.getByText('Permit holder reached another way')).toBeVisible();
    await expect(carol.getByText('I sent a letter, and Bob called back.')).toBeVisible();
    await expect(carol.getByRole('heading', { name: 'Where the case is' })).toBeHidden();
    await expectAccessible(carol);
  });

  await test.step('the administrator sees the result', async () => {
    await expect(adam.getByText('Holders informed: 1 by email, 1 reached by a clerk.')).toBeVisible(
      { timeout: 15_000 },
    );
    await adam.getByRole('button', { name: 'Search now' }).click();
    await expect(adam.getByText('Nobody had to be reminded.')).toBeVisible();
    await expect(adam.getByText('Started by adam')).toHaveCount(2);
  });
});
