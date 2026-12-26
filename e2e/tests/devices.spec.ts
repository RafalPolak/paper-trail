import { devices, expect, Page, test } from '@playwright/test';
import { expectAccessible, openAs, signIn } from './support';

const PAGES: Record<string, string[]> = {
  alice: ['/applications', '/applications/new', '/enquiries', '/enquiries/new', '/profile'],
  carol: ['/inbox', '/inbox?tab=group', '/cases'],
  adam: [
    '/admin/processes',
    '/admin/processes/pt-enquiry',
    '/admin/renewals',
    '/admin/moratoriums',
  ],
};

/** Nobody should have to scroll sideways to read a page. */
async function expectNoSidewaysScrolling(page: Page): Promise<void> {
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  );
  expect(overflow, `sideways scrolling on ${page.url()}`).toBeLessThanOrEqual(0);
}

for (const [username, paths] of Object.entries(PAGES)) {
  test(`${username} can work on a phone at night`, async ({ browser }) => {
    const { viewport, userAgent, deviceScaleFactor, isMobile, hasTouch } = devices['Pixel 7'];
    const page = await openAs(browser, username, {
      colorScheme: 'dark',
      viewport,
      userAgent,
      deviceScaleFactor,
      isMobile,
      hasTouch,
    });

    for (const path of paths) {
      await page.goto(path);
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
      await expect(page.locator('.skeleton')).toHaveCount(0);
      await expectNoSidewaysScrolling(page);
      await expectAccessible(page);
    }
  });
}

test('the keyboard is enough to get to the content', async ({ page }) => {
  await signIn(page, 'carol');
  await page.goto('/inbox?tab=group');
  await expect(page.getByRole('heading', { name: 'Inbox' })).toBeVisible();

  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: 'Skip to content' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('main')).toBeFocused();
  await page.keyboard.press('Tab');

  await expect(page.getByRole('tab', { name: 'Group tasks' })).toBeFocused();
});
