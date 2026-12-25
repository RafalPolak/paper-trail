import { readFile } from 'node:fs/promises';
import { expect, Page, test } from '@playwright/test';
import { pdf } from './files';
import { expectAccessible, expectEmail, fillProfile, openAs, openTask } from './support';
import { createApplicant } from './test-users';

// P5 calls P3: apply, forget a document, send it later, get into review.
test('an application gets into review after a missing document was sent', async ({ browser }) => {
  const username = await createApplicant('Dora');
  const address = `${Date.now()} Mill Lane, 10115 Riverton`;
  const note = `The photos are missing for ${address}.`;
  const dora = await openAs(browser, username);
  const carol = await openAs(browser, 'carol');

  await test.step('the applicant drafts an application', async () => {
    await expectAccessible(dora);
    await dora.getByRole('link', { name: 'Apply for a permit' }).click();
    await dora.getByLabel('Address of the site').fill(address);
    await dora.getByLabel('Describe your project').fill('New windows for the front of the house.');
    await dora.getByLabel('Estimated cost in euros').fill('48000');
    await expectAccessible(dora);
    await dora.getByRole('button', { name: 'Save and add documents' }).click();

    await expect(dora.getByText('Verify your identity before you submit.')).toBeVisible();
    await expect(dora.getByRole('button', { name: 'Submit application' })).toBeDisabled();
    await expectAccessible(dora);
  });

  await test.step('the applicant verifies their identity', async () => {
    const applicationPage = dora.url();
    await dora.getByRole('link', { name: 'Open my profile' }).click();
    await fillProfile(dora, `Dora ${username}`);
    await dora.getByRole('button', { name: 'Send for verification' }).click();
    await expect(dora.getByText('Your identity is verified.').first()).toBeVisible();
    await dora.goto(applicationPage);
  });

  await test.step('the applicant uploads one of two documents and submits', async () => {
    await upload(dora, 'Upload proof of ownership', 'deed.pdf', `Deed for ${address}`);
    await expect(dora.getByRole('button', { name: 'deed.pdf' })).toBeVisible();
    await expect(dora.getByText('One document is still missing.')).toBeVisible();
    await dora.getByRole('button', { name: 'Submit application' }).click();
    await expect(dora.getByText('A clerk is checking your documents.')).toBeVisible();
    await expectAccessible(dora);
  });

  await test.step('a clerk reads the document and asks for the missing one', async () => {
    await openTask(carol, address);
    const downloading = carol.waitForEvent('download');
    await carol.getByRole('button', { name: 'deed.pdf' }).click();
    const downloaded = await readFile(await (await downloading).path(), 'latin1');
    expect(downloaded).toContain(`Deed for ${address}`);

    await expect(carol.getByLabel('Ask for photos of the site')).toBeChecked();
    await carol.getByLabel('What is wrong?').fill(note);
    await expectAccessible(carol);
    await carol.getByRole('button', { name: 'Ask for documents' }).click();
    await expect(carol.getByText('We are asking the applicant')).toBeVisible();
  });

  await test.step('the applicant sends it', async () => {
    await expectEmail(`${username}@paper-trail.example`, note);
    await dora.reload();
    await expect(dora.getByText(note)).toBeVisible();
    await expect(dora.getByRole('button', { name: 'Send documents' })).toBeDisabled();
    await upload(dora, 'Upload photos of the site', 'photos.pdf', 'Photos');
    await expect(dora.getByRole('button', { name: 'photos.pdf' })).toBeVisible();
    await expectAccessible(dora);
    await dora.getByRole('button', { name: 'Send documents' }).click();
    await expect(dora.getByText('A clerk is checking your documents.')).toBeVisible();
  });

  await test.step('a clerk accepts everything', async () => {
    await openTask(carol, address);
    await expect(carol.getByText('We already asked for this')).toBeVisible();
    await carol.getByRole('button', { name: 'Accept documents' }).click();
    await expect(carol.getByText('Documents accepted.')).toBeVisible();

    await dora.reload();
    await expect(dora.getByText('Our departments review your project next.')).toBeVisible();
    await expectAccessible(dora);
  });
});

async function upload(page: Page, button: string, name: string, text: string): Promise<void> {
  const choosing = page.waitForEvent('filechooser');
  await page.getByRole('button', { name: button }).click();
  await (await choosing).setFiles(pdf(name, text));
}
