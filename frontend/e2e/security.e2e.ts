import { createTask, expect, openBoard, test, uniqueTitle } from './fixtures';

test.describe('Security', () => {
  test('pages are served with the hardening headers', async ({ request }) => {
    const response = await request.get('/login');
    expect(response.status()).toBe(200);
    const headers = response.headers();
    expect(headers['content-security-policy']).toContain("script-src 'self'");
    expect(headers['content-security-policy']).toContain("frame-ancestors 'none'");
    expect(headers['x-frame-options']).toBe('DENY');
    expect(headers['x-content-type-options']).toBe('nosniff');
    expect(headers['referrer-policy']).toBe('strict-origin-when-cross-origin');
    expect(headers['permissions-policy']).toContain('camera=()');
  });

  test('the API and internal endpoints are closed to anonymous callers', async ({ request }) => {
    expect((await request.get('/api/tasks')).status()).toBe(401);
    expect((await request.get('/api/admin/accounts')).status()).toBe(401);
    expect((await request.get('/actuator')).status()).toBe(404);
    expect((await request.get('/actuator/env')).status()).toBe(404);
    expect((await request.get('/error')).status()).toBe(404);
    expect((await request.get('/actuator/health')).status()).toBe(200);
  });

  test('a normal user cannot reach admin endpoints', async ({ request, account }) => {
    const response = await request.get('/api/admin/accounts', { headers: { Authorization: `Bearer ${account.token}` } });
    expect(response.status()).toBe(403);
  });

  test('a forged token is rejected', async ({ request, account }) => {
    const [head, , signature] = account.token.split('.');
    const forged = `${head}.${Buffer.from('{"sub":"admin@example.test","role":"ADMIN"}').toString('base64url')}.${signature ?? ''}`;
    expect((await request.get('/api/tasks', { headers: { Authorization: `Bearer ${forged}` } })).status()).toBe(401);
  });

  test('task text is shown as text, never run as HTML (stored XSS)', async ({ signedIn: page }) => {
    const payload = `<img src=x onerror="window.__xss=1"> ${uniqueTitle('xss')}`;
    await openBoard(page);
    await createTask(page, payload);
    await page.reload();
    await expect(page.getByRole('heading', { name: payload })).toBeVisible();
    expect(await page.evaluate(() => (window as unknown as { __xss?: number }).__xss)).toBeUndefined();
    await expect(page.locator('app-task-card img')).toHaveCount(0);
  });

  test('the session token is kept out of persistent storage', async ({ signedIn: page }) => {
    await openBoard(page);
    const persisted = await page.evaluate(() => JSON.stringify(localStorage));
    expect(persisted).not.toContain('task-token');
    const cookies = await page.context().cookies();
    expect(cookies.map(cookie => cookie.name)).not.toContain('task-token');
  });
});
