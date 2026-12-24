import { defineConfig, devices } from '@playwright/test';

const hostRules = process.env['HOST_RULES'];

export default defineConfig({
  testDir: 'tests',
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    ...devices['Desktop Chrome'],
    baseURL: process.env['BASE_URL'] ?? 'http://localhost:8090',
    trace: 'retain-on-failure',
    launchOptions: { args: hostRules ? [`--host-resolver-rules=${hostRules}`] : [] },
  },
});
