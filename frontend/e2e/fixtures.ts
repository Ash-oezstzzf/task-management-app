import { randomUUID } from 'node:crypto';
import { Page, expect, test as base } from '@playwright/test';

export interface Account {
  email: string;
  password: string;
  token: string;
}

/**
 * account: one real user per worker, registered through the API (keeps tests fast and well under
 * the sign-in rate limit).
 * signedIn: a page that starts with that user's session, in English.
 */
export const test = base.extend<{ signedIn: Page }, { account: Account }>({
  account: [
    async ({ playwright }, use, workerInfo) => {
      const api = await playwright.request.newContext({ baseURL: workerInfo.project.use.baseURL });
      const email = `e2e-${Date.now()}-${workerInfo.workerIndex}@example.test`;
      const password = `e2e-${randomUUID()}`;
      const response = await api.post('/api/auth/register', { data: { email, password } });
      expect(response.status(), await response.text()).toBe(201);
      const { token } = (await response.json()) as { token: string };
      await use({ email, password, token });
      await api.dispose();
    },
    { scope: 'worker' }
  ],

  signedIn: async ({ page, account }, use) => {
    await page.addInitScript(token => {
      // Only on the first load of the tab, so sign-out tests can really sign out.
      if (!sessionStorage.getItem('e2e-init')) {
        sessionStorage.setItem('e2e-init', '1');
        sessionStorage.setItem('task-token', token);
      }
      if (!localStorage.getItem('taskflow-lang')) localStorage.setItem('taskflow-lang', 'en');
    }, account.token);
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
