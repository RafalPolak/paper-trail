import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { defineConfig, devices } from '@playwright/test';

const hostRules = process.env['HOST_RULES'];

/** Changes things for everybody, so nothing else may run at the same time. */
const ALONE = /all-processes/;

export default defineConfig({
  testDir: 'tests',
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  projects: [
    { name: 'journeys', testIgnore: ALONE },
    { name: 'alone', testMatch: ALONE, dependencies: ['journeys'] },
  ],
  use: {
    ...devices['Desktop Chrome'],
    baseURL: process.env['BASE_URL'] ?? 'http://localhost:8090',
    trace: 'retain-on-failure',
    launchOptions: {
      args: hostRules ? [`--host-resolver-rules=${hostRules}`] : [],
      // By default, downloads go to test-results. In Compose on Windows that is a mounted Windows
      // folder, and Chromium cancels every download it should write there.
      downloadsPath: join(tmpdir(), 'paper-trail-downloads'),
    },
  },
});
