import { randomUUID } from 'node:crypto';
import { APIRequestContext, Cookie, Page, expect, test as base } from '@playwright/test';

export interface Account {
  email: string;
  password: string;
  /** The HttpOnly session cookie issued at registration, for API-level checks. */
  session: Cookie;
}

export const SESSION_COOKIE = '__Host-taskflow-session';

/**
 * Registers through the API the way the app does: fetch the CSRF cookie first, then echo it in the
 * X-XSRF-TOKEN header. Returns the session cookie the server set.
 */
export async function registerViaApi(api: APIRequestContext, email: string, password: string): Promise<Cookie> {
  await api.get('/api/auth/session');
  const xsrf = (await api.storageState()).cookies.find(cookie => cookie.name === 'XSRF-TOKEN');
  expect(xsrf, 'the server hands out a CSRF cookie').toBeDefined();
  const response = await api.post('/api/auth/register', {
    data: { email, password },
    headers: { 'X-XSRF-TOKEN': xsrf!.value }
  });
  expect(response.status(), await response.text()).toBe(201);
  const session = (await api.storageState()).cookies.find(cookie => cookie.name === SESSION_COOKIE);
  expect(session, 'the server sets the session cookie').toBeDefined();
  return session!;
}

/**
 * account: one real user per worker, registered through the API (keeps tests fast and well under
 * the sign-in rate limit).
 * signedIn: a page whose browser already holds that user's session cookie, in English.
 */
export const test = base.extend<{ signedIn: Page }, { account: Account }>({
  account: [
    async ({ playwright }, use, workerInfo) => {
      const api = await playwright.request.newContext({ baseURL: workerInfo.project.use.baseURL });
      const email = `e2e-${Date.now()}-${workerInfo.workerIndex}@example.test`;
      const password = `e2e-${randomUUID()}`;
      const session = await registerViaApi(api, email, password);
      await use({ email, password, session });
      await api.dispose();
    },
    { scope: 'worker' }
  ],

  signedIn: async ({ page, account }, use) => {
    await page.context().addCookies([account.session]);
    await page.addInitScript(() => {
      if (!localStorage.getItem('taskflow-lang')) localStorage.setItem('taskflow-lang', 'en');
    });
    await use(page);
  }
});

export { expect };

/** A title no other test (or earlier run) uses, so tests stay independent on a shared database. */
export function uniqueTitle(label: string): string {
  return `${label} ${Date.now().toString(36)}${Math.floor(Math.random() * 1e4)}`;
}

/** Opens the board and waits for the tasks to load. */
export async function openBoard(page: Page): Promise<void> {
  await page.goto('/board');
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await expect(page.locator('.board-panel')).toHaveAttribute('aria-busy', 'false');
}

/** Creates a task through the UI and waits until it is on the board. */
export async function createTask(page: Page, title: string, assignee = 'E2E Tester'): Promise<void> {
  await page.getByRole('button', { name: 'New task' }).first().click();
  const dialog = page.getByRole('dialog', { name: 'Create a task' });
  await dialog.getByLabel('Task title').fill(title);
  await dialog.getByLabel('Assignee').fill(assignee);
  await dialog.getByRole('button', { name: 'Add task' }).click();
  await expect(dialog).toBeHidden();
  await expect(page.getByRole('heading', { name: title })).toBeVisible();
}
