import AxeBuilder from '@axe-core/playwright';
import { Page } from '@playwright/test';
import { expect, openBoard, test } from './fixtures';

/** WCAG 2.1 level A and AA rules, the level EU accessibility law (EN 301 549) refers to. */
async function expectNoViolations(page: Page, context: string): Promise<void> {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const summary = results.violations.map(v => `${v.id} (${v.impact}): ${v.help} — ${v.nodes.map(n => n.target.join(' ')).slice(0, 3).join(' | ')}`);
  expect(summary, `${context} has accessibility violations`).toEqual([]);
}

test.describe('Accessibility (axe, WCAG 2.1 AA)', () => {
  test('sign-in page, in both languages', async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('taskflow-lang', 'en'));
    await page.goto('/login');
    await page.getByRole('button', { name: 'Sign in' }).click(); // show the error state too
    await expectNoViolations(page, 'sign-in page');
    await page.getByRole('combobox', { name: 'Language' }).selectOption('de');
    await expectNoViolations(page, 'German sign-in page');
  });

  test('board', async ({ signedIn: page }) => {
    await openBoard(page);
    await expectNoViolations(page, 'board');
  });

  test('task form dialog with validation errors', async ({ signedIn: page }) => {
    await openBoard(page);
    await page.getByRole('button', { name: 'New task' }).first().click();
    await page.getByRole('dialog').getByRole('button', { name: 'Add task' }).click();
    await expectNoViolations(page, 'task form');
  });

  test('settings dialog', async ({ signedIn: page }) => {
    await openBoard(page);
    await page.getByRole('button', { name: 'Settings' }).click();
    await expect(page.getByRole('dialog', { name: 'Board settings' })).toBeVisible();
    await expectNoViolations(page, 'settings dialog');
  });

  test('activity page', async ({ signedIn: page }) => {
    await page.goto('/activity');
    await expect(page.getByRole('heading', { name: 'Team activity.' })).toBeVisible();
    await expectNoViolations(page, 'activity page');
  });
});
