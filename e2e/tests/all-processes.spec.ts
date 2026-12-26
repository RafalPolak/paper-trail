import { expect, test } from '@playwright/test';
import {
  expectAccessible,
  expectEmail,
  fillProfile,
  letPermitExpireIn,
  openAs,
  openTask,
  passInspection,
  payFee,
  recommendApproval,
  reject,
  upload,
} from './support';
import { createApplicant } from './test-users';

// One applicant meets all seven processes. It also declares a moratorium, which gives every open case
// a new task. That would disturb the other tests, so this one runs alone, after them.
test('Mia goes through all seven processes', async ({ browser }) => {
  test.setTimeout(180_000);
  const username = await createApplicant('Mia');
  const email = `${username}@paper-trail.example`;
  const address = `7 ${username} Street, 10115 Riverton`;
  const mia = await openAs(browser, username);
  const carol = await openAs(browser, 'carol');
  const oscar = await openAs(browser, 'oscar');
  const adam = await openAs(browser, 'adam');

  await test.step('P1 General enquiry', async () => {
    const answer = `Yes, because the house is near the river, ${username}.`;
    await mia.goto('/enquiries/new');
    await mia.getByLabel('What is it about?').fill(`Balcony of ${username}`);
    await mia.getByLabel('Your question').fill('Do I need a permit for a balcony?');
    await mia.getByRole('button', { name: 'Send question' }).click();
    await openTask(carol, `Balcony of ${username}`);
    await carol.getByLabel('Your answer').fill(answer);
    await carol.getByRole('button', { name: 'Send answer' }).click();
    await expectEmail(email, answer);
  });

  await test.step('P2 Applicant verification', async () => {
    const nickname = `Amelia ${username}`;
    await mia.getByRole('link', { name: 'My profile' }).click();
    await fillProfile(mia, nickname);
    await mia.getByRole('button', { name: 'Send for verification' }).click();
    await openTask(carol, nickname);
    await carol.getByRole('radio', { name: 'Yes, confirm the identity' }).check();
    await carol.getByRole('button', { name: 'Save decision' }).click();
    await expect(carol.getByText('Identity confirmed.')).toBeVisible();
  });

  const id = await test.step('P5 Permit application starts', async () => {
    await mia.goto('/applications/new');
    await mia.getByLabel('Address of the site').fill(address);
    await mia.getByLabel('Describe your project').fill('A balcony facing the river.');
    await mia.getByLabel('Estimated cost in euros').fill('30000');
    await mia.getByLabel('The site is in the flood zone').check();
    await mia.getByRole('button', { name: 'Save and add documents' }).click();
    await upload(mia, 'Upload proof of ownership', 'deed.pdf', 'Deed');
    await expect(mia.getByRole('button', { name: 'deed.pdf' })).toBeVisible();
    await mia.getByRole('button', { name: 'Submit application' }).click();
    await payFee(mia);
    return mia.url().split('/').pop() ?? '';
  });

  await test.step('P3 Document check', async () => {
    await openTask(carol, address);
    await carol.getByLabel('What is wrong?').fill('The photos are missing.');
    await carol.getByRole('button', { name: 'Ask for documents' }).click();
    await expect(carol.getByText('We are asking the applicant')).toBeVisible();
    await mia.reload();
    await upload(mia, 'Upload photos of the site', 'photos.pdf', 'Photos');
    await expect(mia.getByRole('button', { name: 'photos.pdf' })).toBeVisible();
    await mia.getByRole('button', { name: 'Send documents' }).click();
    await expect(mia.getByText('A clerk is checking your documents.')).toBeVisible();
    await openTask(carol, address);
    await carol.getByRole('button', { name: 'Accept documents' }).click();
    await expect(carol.getByText('Documents accepted.')).toBeVisible();
  });

  await test.step('P4 Site inspection, next to the departmental review', async () => {
    await passInspection(await openAs(browser, 'ivan'), id, address);
    await recommendApproval(await openAs(browser, 'ethan'), address);
  });

  await test.step('a moratorium reaches every open case', async () => {
    const reason = `The dam above ${username} Street is damaged.`;
    await adam.getByRole('link', { name: 'Moratoriums' }).click();
    await adam.getByLabel('What is on hold, where, and why?').fill(reason);
    await adam.getByRole('button', { name: 'Declare moratorium' }).click();
    await expectAccessible(adam);
    await adam.getByRole('button', { name: 'Yes, declare it' }).click();
    await expect(adam.getByText('Moratorium declared.')).toBeVisible();

    const sam = await openAs(browser, 'sam');
    await expect(async () => {
      await sam.goto('/inbox?tab=group');
      await expect(sam.getByRole('link', { name: address })).toBeVisible({ timeout: 1_000 });
    }).toPass();
    await openTask(sam, address);
    await expect(sam.getByText(reason)).toBeVisible();
    await sam.getByRole('radio', { name: "No, it doesn't" }).check();
    await sam.getByLabel('What does this mean for the decision?').fill('Mia lives above the dam.');
    await expectAccessible(sam);
    await sam.getByRole('button', { name: 'Save assessment' }).click();
    await expect(sam.getByText('Assessment saved.')).toBeVisible();
  });

  await test.step('P5 The application is rejected', async () => {
    await reject(oscar, address, 'The balcony is too close to the river.');
    await mia.reload();
  });

  await test.step('P6 Appeal', async () => {
    await mia.getByLabel('Why is the decision wrong?').fill('The river is 200 metres away.');
    await mia.getByRole('button', { name: 'Send appeal' }).click();
    await expect(mia.getByText('We are looking at your appeal.')).toBeVisible();
    await openTask(carol, address);
    await carol.getByRole('radio', { name: 'Yes, let a panel vote on it' }).check();
    await carol.getByRole('button', { name: 'Save' }).click();
    await expect(carol.getByText('Appeal admitted.')).toBeVisible();
    let votes = 0;
    for (const member of ['paula', 'peter', 'petra', 'quinn']) {
      if (votes === 2) {
        break;
      }
      const page = await openAs(browser, member);
      await page.goto('/inbox');
      await expect(
        page.getByRole('table').or(page.getByText('No tasks on your desk')),
      ).toBeVisible();
      const vote = page.getByRole('link', { name: address });
      if (await vote.isVisible()) {
        await vote.click();
        await page.getByRole('radio', { name: 'Approve the project after all' }).check();
        await page.getByLabel('Why?').fill('The river is far enough away.');
        await page.getByRole('button', { name: 'Save vote' }).click();
        await expect(page.getByText('Vote saved.')).toBeVisible();
        votes += 1;
      }
    }
    await mia.reload();
    await expect(mia.getByText('Your project is approved.')).toBeVisible();
  });

  await test.step('P7 Renewal reminders, almost three years later', async () => {
    await letPermitExpireIn(20, id);
    await adam.getByRole('link', { name: 'Renewals' }).click();
    await adam.getByRole('button', { name: 'Search now' }).click();
    await expectEmail(email, 'please apply for a new permit');
    await mia.reload();
    await expect(mia.getByText('We reminded you that your permit expires soon')).toBeVisible();
  });

  await test.step('the monitor shows the whole way', async () => {
    await adam.goto(`/admin/cases/${id}`);
    await expect(adam.getByRole('heading', { name: /^PT-/ })).toBeVisible();
    for (const process of ['Permit application', 'Document check', 'Site inspection', 'Appeal']) {
      await adam.getByRole('radio', { name: process, exact: true }).click();
      await expect(adam.getByText('This process is over.')).toBeVisible();
    }
    await expectAccessible(adam);
  });
});
