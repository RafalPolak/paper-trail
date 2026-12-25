import { expect, test } from '@playwright/test';
import { expectAccessible, expectEmail, openAs } from './support';

// P1: an applicant asks, a clerk answers, the answer arrives by email.
test('an enquiry travels from the applicant to a clerk and back', async ({ browser }) => {
  const errors: string[] = [];
  const subject = `Fence at number ${Date.now()}`;
  const answer = `Fences up to 2 metres need no permit. Case ${Date.now()}.`;

  const alice = await openAs(browser, 'alice');
  const carol = await openAs(browser, 'carol');
  for (const page of [alice, carol]) {
    page.on('console', (message) => message.type() === 'error' && errors.push(message.text()));
    page.on('pageerror', (error) => errors.push(error.message));
  }

  await test.step('the applicant asks', async () => {
    await alice.getByRole('link', { name: 'My questions' }).click();
    await expect(alice.getByRole('heading', { name: 'My questions' })).toBeVisible();
    await expectAccessible(alice);
    await alice.getByRole('link', { name: 'Ask a question' }).click();
    await alice.getByLabel('What is it about?').fill(subject);
    await alice.getByLabel('Your question').fill('Do I need a permit for a new garden fence?');
    await expectAccessible(alice);
    await alice.getByRole('button', { name: 'Send question' }).click();

    await expect(alice.getByRole('heading', { name: subject })).toBeVisible();
    await expect(alice.getByText('Waiting for an answer')).toBeVisible();
  });

  await test.step('a clerk claims the task and answers', async () => {
    await carol.getByRole('tab', { name: 'Group tasks' }).click();
    await expect(carol.getByRole('link', { name: subject })).toBeVisible({ timeout: 20_000 });
    await expectAccessible(carol);
    await carol.getByRole('link', { name: subject }).click();
    await expect(carol.getByLabel('Your answer')).toBeDisabled();

    await carol.getByRole('button', { name: 'Claim task' }).click();
    await carol.getByLabel('Your answer').fill(answer);
    await expectAccessible(carol);
    await carol.getByRole('button', { name: 'Send answer' }).click();

    await expect(carol.getByText('Answer saved.')).toBeVisible();
    await expect(carol.getByRole('heading', { name: 'Inbox' })).toBeVisible();
    await expect(carol.getByRole('link', { name: subject })).toBeHidden();
  });

  await test.step('the applicant gets the answer by email and in the app', async () => {
    expect(await expectEmail('alice@paper-trail.example', answer)).toContain('Answer to your enquiry');
    await alice.reload();
    await expect(alice.getByText(answer)).toBeVisible();
    await expect(alice.getByText('We emailed you the answer')).toBeVisible();
    await expectAccessible(alice);
  });

  expect(errors).toEqual([]);
});

test('an applicant cannot open the question of another applicant', async ({ browser }) => {
  const alice = await openAs(browser, 'alice');
  await alice.goto('/enquiries');
  await alice.getByRole('listitem').getByRole('link').first().click();
  await expect(alice.getByRole('heading', { name: 'What happened so far' })).toBeVisible();

  const bob = await openAs(browser, 'bob');
  await bob.goto(alice.url());

  await expect(bob.getByRole('alert')).toContainText("We couldn't find this enquiry.");
});
