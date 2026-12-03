import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests run against the real stack (Angular served by Spring Boot, PostgreSQL behind it).
 * Start the app first, then: E2E_BASE_URL=http://localhost:18090 npm run e2e
 * Locally the installed Microsoft Edge is used; CI installs Playwright's Chromium.
 */
export default defineConfig({
  testDir: './e2e',
  testMatch: '**/*.e2e.ts',
  fullyParallel: true,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  workers: process.env['CI'] ? 2 : 1,
  reporter: process.env['CI'] ? [['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: process.env['E2E_BASE_URL'] ?? 'http://localhost:18090',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    locale: 'en-US'
  },
  projects: [
    process.env['CI']
      ? { name: 'chromium', use: { ...devices['Desktop Chrome'] } }
      : { name: 'edge', use: { ...devices['Desktop Edge'], channel: 'msedge' } }
  ]
});
