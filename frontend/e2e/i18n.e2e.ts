import { expect, openBoard, test } from './fixtures';

test.describe('Language', () => {
  test('switches to German, remembers the choice and translates the tab title', async ({ signedIn: page }) => {
    await openBoard(page);
    await page.getByRole('combobox', { name: 'Language' }).selectOption('de');

    await expect(page.locator('html')).toHaveAttribute('lang', 'de');
    await expect(page.getByRole('heading', { name: 'Fortschritt sichtbar machen.' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Neue Aufgabe' })).toBeVisible();

    await page.getByRole('link', { name: /Aktivität/ }).click();
    await expect(page).toHaveTitle('Aktivität | Taskflow');

    await page.reload();
    await expect(page.getByRole('heading', { name: 'Team-Aktivität.' })).toBeVisible();

    await page.getByRole('combobox', { name: 'Sprache' }).selectOption('en');
    await expect(page).toHaveTitle('Activity | Taskflow');
  });

  test('offers the language switch before signing in', async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('taskflow-lang', 'en'));
    await page.goto('/login');
    await page.getByRole('combobox', { name: 'Language' }).selectOption('de');
    await expect(page.getByRole('heading', { name: 'Willkommen zurück' })).toBeVisible();
    await expect(page.getByLabel('Passwort')).toBeVisible();
  });

  test('switches to Hindi and then French from the sign-in page', async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('taskflow-lang', 'en'));
    await page.goto('/login');
    await page.getByRole('combobox', { name: 'Language' }).selectOption('hi');
    await expect(page.locator('html')).toHaveAttribute('lang', 'hi');
    await expect(page.getByRole('heading', { name: 'फिर से स्वागत है' })).toBeVisible();
    await page.getByRole('combobox', { name: 'भाषा' }).selectOption('fr');
    await expect(page.getByRole('heading', { name: 'Bon retour' })).toBeVisible();
    await expect(page).toHaveTitle('Connexion | Taskflow');
  });
});
