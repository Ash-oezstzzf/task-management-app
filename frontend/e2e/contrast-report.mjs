// One-off diagnostic: prints every colour-contrast failure axe finds on the main screens.
import { chromium } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const base = process.env.E2E_BASE_URL ?? 'http://localhost:18090';
const browser = await chromium.launch({ channel: 'msedge' });
const context = await browser.newContext();
const page = await context.newPage();
const register = await page.request.post(`${base}/api/auth/register`, { data: { email: `contrast-${Date.now()}@example.test`, password: `contrast-${Math.random().toString(36).slice(2)}-xx` } });
const { token } = await register.json();
const seen = new Map();
async function scan(label) {
  const results = await new AxeBuilder({ page }).withRules(['color-contrast']).analyze();
  for (const v of results.violations) for (const n of v.nodes) {
    const d = n.any[0]?.data ?? {};
    const key = `${d.fgColor} on ${d.bgColor}`;
    const entry = seen.get(key) ?? { ratio: d.contrastRatio, need: d.expectedContrastRatio, size: d.fontSize, targets: new Set() };
    entry.targets.add(`${label}: ${n.target.join(' ')}`);
    seen.set(key, entry);
  }
}
await page.goto(`${base}/login`);
await page.getByRole('button', { name: 'Sign in' }).click();
await scan('login');
await page.evaluate(t => sessionStorage.setItem('task-token', t), token);
await page.goto(`${base}/board`);
await page.waitForSelector('app-task-card');
await scan('board');
await page.getByRole('button', { name: 'New task' }).first().click();
await page.getByRole('dialog').getByRole('button', { name: 'Add task' }).click();
await scan('form');
await page.keyboard.press('Escape');
await page.goto(`${base}/activity`);
await scan('activity');
for (const [colors, e] of seen) console.log(`${colors}  ratio ${e.ratio} (needs ${e.need}, ${e.size})\n    ${[...e.targets].slice(0, 6).join('\n    ')}`);
await browser.close();
