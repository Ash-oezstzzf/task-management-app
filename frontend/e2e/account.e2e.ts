import { randomUUID } from 'node:crypto';
import { APIRequestContext, Page } from '@playwright/test';
import { expect, registerViaApi, test } from './fixtures';

/**
 * Account security from the settings dialog. Each test registers its own account, because changing the
 * password or signing out everywhere ends the sessions that other tests share. The API context keeps the
 * session from registration, standing in for a second device.
 */
test.describe('Account security', () => {
  let otherDevice: APIRequestContext;
  let password: string;

  test.beforeEach(async ({ page, playwright, baseURL }) => {
    await page.addInitScript(() => localStorage.setItem('taskflow-lang', 'en'));
    otherDevice = await playwright.request.newContext({ baseURL });
    password = `e2e-${randomUUID()}`;
    const session = await registerViaApi(otherDevice, `e2e-account-${randomUUID()}@example.test`, password);
    await page.context().addCookies([session]);
  });

  test.afterEach(async () => {
    await otherDevice.dispose();
  });

  async function openSettings(page: Page) {
    await page.goto('/board');
    await page.getByRole('button', { name: 'Settings' }).click();
    return page.getByRole('dialog', { name: 'Board settings' });
  }

  test('changes the password and signs out every other device', async ({ page }) => {
    const dialog = await openSettings(page);
    const next = `e2e-new-${randomUUID()}`;
    await dialog.getByLabel('Current password').fill('not-the-password');
    await dialog.getByLabel('New password', { exact: true }).fill(next);
    await dialog.getByLabel('Confirm new password').fill(next);
    await dialog.getByRole('button', { name: 'Change password' }).click();
    await expect(dialog.getByRole('alert')).toHaveText('Your current password isn’t right.');

    await dialog.getByLabel('Current password').fill(password);
    await dialog.getByLabel('New password', { exact: true }).fill(next);
    await dialog.getByLabel('Confirm new password').fill(next);
    await dialog.getByRole('button', { name: 'Change password' }).click();
    await expect(dialog.getByRole('status')).toHaveText(/Password changed/);

    expect((await otherDevice.get('/api/tasks')).status()).toBe(401);
    await page.goto('/activity');
    await expect(page).toHaveURL(/\/activity$/);
  });

  test('signs out everywhere', async ({ page }) => {
    const dialog = await openSettings(page);
    await dialog.getByRole('button', { name: 'Sign out everywhere' }).click();
    await expect(page).toHaveURL(/\/login$/);
    expect((await otherDevice.get('/api/tasks')).status()).toBe(401);
  });
});
