import { expect, Page, test } from '@playwright/test';
import { expectAccessible, expectEmail, openAs } from './support';
import { createApplicant } from './test-users';

async function fillProfile(page: Page, fullName: string): Promise<void> {
  await page.getByLabel('Full name').fill(fullName);
  await page.getByLabel('Date of birth').fill('1988-04-12');
  await page.getByLabel('Street and number').fill('12 Mill Lane');
  await page.getByLabel('Postal code').fill('10115');
  await page.getByLabel('City').fill('Riverton');
  await page.getByLabel('Document number').fill(`ID-${Date.now()}`);
}

// P2, the short way: no doubts, no clerk.
test('an ordinary applicant is verified right away', async ({ browser }) => {
  const username = await createApplicant('Ada');
  const ada = await openAs(browser, username);

  await ada.getByRole('link', { name: 'My profile' }).click();
  await expectAccessible(ada);
  await fillProfile(ada, `Ada ${username}`);
  await ada.getByRole('button', { name: 'Send for verification' }).click();

  await expect(ada.getByText('You are all set to apply for permits.')).toBeVisible();
  await expectAccessible(ada);
});

// P2, the long way: a clerk rejects, the applicant corrects, the clerk confirms.
test('a doubtful applicant is rejected, corrects the details and is verified', async ({ browser }) => {
  const username = await createApplicant('Ben');
  const nickname = `Benny ${username}`;
  const fullName = `Ben ${username}`;
  const reason = `Please use the name in your account, ${username}.`;
  const ben = await openAs(browser, username);
  const carol = await openAs(browser, 'carol');

  await test.step('the applicant enters another name than in the account', async () => {
    await ben.getByRole('link', { name: 'My profile' }).click();
    await fillProfile(ben, nickname);
    await ben.getByRole('button', { name: 'Send for verification' }).click();
    await expect(ben.getByText('A clerk is checking your details.')).toBeVisible();
    await expectAccessible(ben);
  });

  await test.step('a clerk rejects with a reason', async () => {
    await openTask(carol, nickname);
    await expect(carol.getByText('The name differs from the one in the account.')).toBeVisible();
    await carol.getByRole('radio', { name: 'No, send the details back' }).check();
    await carol.getByLabel('Reason').fill(reason);
    await expectAccessible(carol);
    await carol.getByRole('button', { name: 'Save decision' }).click();
    await expect(carol.getByText('Decision saved.')).toBeVisible();
  });

  await test.step('the applicant learns why and corrects the name', async () => {
    await expectEmail(`${username}@paper-trail.example`, reason);
    await ben.reload();
    await expect(ben.getByText(reason)).toBeVisible();
    await expectAccessible(ben);
    await ben.getByLabel('Full name').fill(fullName);
    await ben.getByRole('button', { name: 'Send for verification' }).click();
    await expect(ben.getByText('A clerk is checking your details.')).toBeVisible();
  });

  await test.step('a clerk confirms the second attempt', async () => {
    await openTask(carol, fullName);
    await expect(carol.getByText('An earlier attempt was rejected.')).toBeVisible();
    await carol.getByRole('radio', { name: 'Yes, confirm the identity' }).check();
    await carol.getByRole('button', { name: 'Save decision' }).click();
    await expect(carol.getByText('The applicant is verified.')).toBeVisible();

    await ben.reload();
    await expect(ben.getByText('You are all set to apply for permits.')).toBeVisible();
  });
});

async function openTask(clerk: Page, title: string): Promise<void> {
  await clerk.goto('/inbox?tab=group');
  await clerk.getByRole('link', { name: title }).click();
  await clerk.getByRole('button', { name: 'Claim task' }).click();
}
