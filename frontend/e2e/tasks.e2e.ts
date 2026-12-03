import { createTask, expect, openBoard, test, uniqueTitle } from './fixtures';

test.describe('Working with tasks', () => {
  test('creates a task, moves it through the workflow and logs each change', async ({ signedIn: page }) => {
    const title = uniqueTitle('Ship release notes');
    await openBoard(page);
    await createTask(page, title, 'Ada Lovelace');

    const todo = page.locator('.lane-todo');
    await expect(todo.getByRole('heading', { name: title })).toBeVisible();

    await page.getByRole('button', { name: `Move to In progress: ${title}` }).click();
    await expect(page.locator('.lane-in_progress').getByRole('heading', { name: title })).toBeVisible();
    await page.getByRole('button', { name: `Move to Done: ${title}` }).click();
    await expect(page.locator('.lane-done').getByRole('heading', { name: title })).toBeVisible();

    await page.getByRole('link', { name: /Activity/ }).click();
    await expect(page).toHaveURL(/\/activity$/);
    const log = page.locator('.activity-list');
    await expect(log).toContainText(`Added “${title}” for Ada Lovelace.`);
    await expect(log).toContainText(`Moved “${title}” to Done.`);
    await expect(page.getByText('3 actions this session')).toBeVisible();
  });

  test('keeps the board after a refresh on a deep link', async ({ signedIn: page }) => {
    const title = uniqueTitle('Persisted task');
    await openBoard(page);
    await createTask(page, title);
    await page.reload();
    await expect(page.getByRole('heading', { name: title })).toBeVisible();
  });

  test('finds tasks by search and status filter', async ({ signedIn: page }) => {
    const title = uniqueTitle('Searchable');
    await openBoard(page);
    await createTask(page, title, 'Grace Hopper');

    await page.getByRole('searchbox', { name: 'Search tasks' }).fill(title);
    await expect(page.locator('app-task-card')).toHaveCount(1);
    await page.getByRole('combobox', { name: 'Filter tasks by status' }).selectOption('DONE');
    await expect(page.getByText('No tasks match these filters')).toBeVisible();
    await page.getByRole('combobox', { name: 'Filter tasks by status' }).selectOption('TODO');
    await expect(page.locator('app-task-card')).toHaveCount(1);
  });

  test('validates the task form and closes it with Escape', async ({ signedIn: page }) => {
    await openBoard(page);
    await page.getByRole('button', { name: 'New task' }).first().click();
    const dialog = page.getByRole('dialog', { name: 'Create a task' });
    await expect(dialog.getByLabel('Task title')).toBeFocused();

    await dialog.getByRole('button', { name: 'Add task' }).click();
    await expect(dialog.getByText('Give the task a title.')).toBeVisible();
    await expect(dialog.getByText('Name who will do this task.')).toBeVisible();

    await page.keyboard.press('Escape');
    await expect(dialog).toBeHidden();
    await expect(page.getByRole('button', { name: 'New task' }).first()).toBeFocused();
  });

  test('asks before deleting and only deletes after confirmation', async ({ signedIn: page }) => {
    const title = uniqueTitle('Disposable');
    await openBoard(page);
    await createTask(page, title);

    await page.getByRole('button', { name: `Delete ${title}` }).click();
    const confirm = page.getByRole('alertdialog', { name: 'Delete this task?' });
    await expect(confirm).toContainText(title);
    await confirm.getByRole('button', { name: 'Keep task' }).click();
    await expect(page.getByRole('heading', { name: title })).toBeVisible();

    await page.getByRole('button', { name: `Delete ${title}` }).click();
    await page.getByRole('alertdialog').getByRole('button', { name: 'Delete task' }).click();
    await expect(page.getByRole('heading', { name: title })).toBeHidden();
    await page.reload();
    await expect(page.getByRole('heading', { name: title })).toBeHidden();
  });
});
