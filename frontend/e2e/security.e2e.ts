import { SESSION_COOKIE, createTask, expect, openBoard, test, uniqueTitle } from './fixtures';

const withSession = (value: string) => ({ headers: { Cookie: `${SESSION_COOKIE}=${value}` } });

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
    const response = await request.get('/api/admin/accounts', withSession(account.session.value));
    expect(response.status()).toBe(403);
  });

  test('a forged token is rejected', async ({ request, account }) => {
    const [head, , signature] = account.session.value.split('.');
    const forged = `${head}.${Buffer.from('{"sub":"admin@example.test","role":"ADMIN"}').toString('base64url')}.${signature ?? ''}`;
    expect((await request.get('/api/tasks', withSession(forged))).status()).toBe(401);
  });

  test('the strict CSP (no unsafe-inline) is never violated by the app itself', async ({ signedIn: page }) => {
    const violations: string[] = [];
    page.on('console', message => {
      if (message.type() === 'error' && /Content.Security.Policy/i.test(message.text())) violations.push(message.text());
    });
    const response = await page.goto('/board');
    expect(response?.headers()['content-security-policy']).not.toContain('unsafe-inline');
    await openBoard(page);
    await page.getByRole('button', { name: 'New task' }).first().click();
    await expect(page.getByRole('dialog', { name: 'Create a task' })).toBeVisible();
    await page.keyboard.press('Escape');
    await page.getByRole('link', { name: 'Activity' }).click();
    await expect(page).toHaveURL(/\/activity$/);
    expect(violations).toEqual([]);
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

  test('the session lives in an HttpOnly cookie that page scripts cannot read', async ({ signedIn: page, account }) => {
    await openBoard(page);
    const visibleToScripts = await page.evaluate(() => ({
      cookies: document.cookie,
      storage: JSON.stringify(localStorage) + JSON.stringify(sessionStorage)
    }));
    expect(visibleToScripts.cookies).not.toContain(SESSION_COOKIE);
    expect(visibleToScripts.storage).not.toContain(account.session.value);
    const session = (await page.context().cookies()).find(cookie => cookie.name === SESSION_COOKIE);
    expect(session).toMatchObject({ httpOnly: true, secure: true, sameSite: 'Strict' });
  });

  test('changes without the CSRF token are refused, even with a valid session', async ({ request, account }) => {
    const response = await request.post('/api/tasks', {
      ...withSession(account.session.value),
      data: { title: 'Forged from another site', assignee: 'Attacker' }
    });
    expect(response.status()).toBe(403);
  });
});
