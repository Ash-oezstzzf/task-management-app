import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationRef } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AppComponent } from './app.component';
import { appConfig } from './app.config';
import { TaskItem } from './core/tasks/task.model';

/**
 * End-to-end style tests: the real application (router, lazy routes, guards, interceptor, zoneless
 * change detection) bootstrapped exactly like main.ts, with only the HTTP backend faked.
 */
const tasks: TaskItem[] = [
  { id: 't-1', title: 'Prepare release', description: 'Checklist', assignee: 'Sample User', status: 'TODO', priority: 'HIGH', dueDate: null, canEdit: true },
  { id: 't-2', title: 'Review launch', description: null, assignee: 'Demo Teammate', status: 'IN_PROGRESS', priority: 'MEDIUM', dueDate: null, canEdit: true }
];

let appRef: ApplicationRef;
let http: HttpTestingController;

const session = { email: 'tester@example.test', role: 'USER', expiresAt: '2030-01-01T00:00:00Z' };

/** Boots the app; the route guards ask the server for the session first, answered here. */
async function start(path: string, signedIn: boolean): Promise<void> {
  history.replaceState({}, '', path);
  document.body.appendChild(document.createElement('app-root'));
  appRef = await bootstrapApplication(AppComponent, { providers: [...appConfig.providers, provideHttpClientTesting()] });
  http = appRef.injector.get(HttpTestingController);
  // Not stable() here: the app cannot become stable while the session check is still unanswered.
  for (let i = 0; i < 5; i++) await new Promise(resolve => setTimeout(resolve));
  const check = http.expectOne('/api/auth/session');
  if (signedIn) check.flush(session);
  else check.flush(null, { status: 204, statusText: 'No Content' });
  await stable();
}

/** Waits for lazy routes, pending promises and the next render. */
async function stable(): Promise<void> {
  for (let i = 0; i < 5; i++) {
    await new Promise(resolve => setTimeout(resolve));
    await appRef.whenStable();
  }
}

const page = () => document.querySelector('app-root') as HTMLElement;
const $ = <T extends Element = HTMLElement>(selector: string) => page().querySelector<T>(selector);
const chooseLanguage = (code: string) => {
  const picker = $<HTMLSelectElement>('.topbar .lang-toggle')!;
  picker.value = code;
  picker.dispatchEvent(new Event('change'));
};
const $$ = (selector: string) => Array.from(page().querySelectorAll<HTMLElement>(selector));
const text = () => page().textContent ?? '';

function type(selector: string, value: string): void {
  const input = $<HTMLInputElement>(selector)!;
  input.value = value;
  input.dispatchEvent(new Event('input'));
  input.dispatchEvent(new Event('blur'));
}

describe('Taskflow app', () => {
  beforeEach(() => {
    sessionStorage.clear();
    localStorage.setItem('taskflow-lang', 'en');
  });

  afterEach(() => {
    // The sign-in page asks once which options the server has on; tests that do not care answer "none".
    http.match('/api/auth/human-check').forEach(request => request.flush({ siteKey: null, emailCodes: false }));
    http.verify();
    appRef.destroy();
    document.querySelector('app-root')?.remove();
    sessionStorage.clear();
  });

  it('sends signed-out visitors to the sign-in page', async () => {
    await start('/board', false);
    expect(location.pathname).toBe('/login');
    expect($('h1')?.textContent).toContain('Welcome back');
  });

  it('validates the form before calling the API, then shows the server error', async () => {
    await start('/login', false);
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    expect(text()).toContain('Enter your email address.');
    http.expectNone('/api/auth/login');

    type('#email', 'nobody@example.test');
    type('#password', 'wrong-password-123');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    http.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });
    await stable();
    expect($('.error')?.textContent).toContain('Email or password is incorrect.');
    expect($<HTMLButtonElement>('button[type=submit]')!.textContent).not.toContain('Please wait');
  });

  it('resets a forgotten password with the emailed code', async () => {
    await start('/login', false);
    http.expectOne('/api/auth/human-check').flush({ siteKey: null, emailCodes: true });
    await stable();
    $<HTMLButtonElement>('.auth-link')!.click();
    await stable();
    expect($('h1')?.textContent).toContain('Reset your password');
    expect(document.activeElement).toBe($('h1'));

    type('#email', 'ada@example.test');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    const forgot = http.expectOne('/api/auth/password/forgot');
    expect(forgot.request.body).toEqual({ email: 'ada@example.test' });
    forgot.flush(null, { status: 202, statusText: 'Accepted' });
    await stable();
    expect($('h1')?.textContent).toContain('Choose a new password');
    expect(text()).toContain('ada@example.test');
    expect($<HTMLButtonElement>('.auth-link.resend')!.disabled).toBe(true);

    type('#code', '12345');
    type('#new-password', 'a-brand-new-passphrase');
    type('#confirm-new-password', 'a-brand-new-passphrase');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    expect(text()).toContain('Enter the 6 digits from the email.');
    http.expectNone('/api/auth/password/reset');

    type('#code', '123456');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    const reset = http.expectOne('/api/auth/password/reset');
    expect(reset.request.body).toEqual({ email: 'ada@example.test', code: '123456', password: 'a-brand-new-passphrase' });
    reset.flush(session);
    await stable();
    http.expectOne('/api/tasks').flush(tasks);
    await stable();
    expect(location.pathname).toBe('/board');
  });

  it('will not sign up until both passwords match', async () => {
    await start('/login', false);
    $<HTMLButtonElement>('.auth-switch')!.click();
    http.expectOne('/api/auth/human-check').flush({ siteKey: null, emailCodes: false });
    await stable();
    type('#email', 'new.user@example.test');
    type('#password', 'long-enough-password');
    type('#confirm-password', 'long-enough-passw0rd');
    await stable();
    expect($('#confirm-password-error')?.textContent).toContain('The passwords don’t match.');
    expect($('#confirm-password')!.getAttribute('aria-invalid')).toBe('true');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    http.expectNone('/api/auth/register');

    type('#confirm-password', 'long-enough-password');
    await stable();
    expect($('#confirm-password-error')).toBeNull();
  });

  it('asks for the emailed code after sign-up when the server wants it confirmed', async () => {
    await start('/login', false);
    http.expectOne('/api/auth/human-check').flush({ siteKey: null, emailCodes: true });
    await stable();
    $<HTMLButtonElement>('.auth-switch')!.click();
    await stable();
    type('#email', 'new.user@example.test');
    type('#password', 'long-enough-password');
    type('#confirm-password', 'long-enough-password');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    http.expectOne('/api/auth/register').flush({ email: 'new.user@example.test', verificationRequired: true }, { status: 202, statusText: 'Accepted' });
    await stable();
    expect($('h1')?.textContent).toContain('Check your email');
    expect(location.pathname).toBe('/login');

    type('#code', '654321');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();
    http.expectOne('/api/auth/verify-email').flush({ reason: 'CODE_WRONG' }, { status: 400, statusText: 'Bad Request' });
    await stable();
    expect($('.error')?.textContent).toContain('That code isn’t right.');
  });

  it('registers, then opens the board with the tasks from the API', async () => {
    await start('/login', false);
    $<HTMLButtonElement>('.auth-switch')!.click();
    http.expectOne('/api/auth/human-check').flush({ siteKey: null });
    await stable();
    expect($('h1')?.textContent).toContain('Create your account');
    expect($('app-human-check')).toBeNull();
    type('#email', 'new.user@example.test');
    type('#password', 'long-enough-password');
    type('#confirm-password', 'long-enough-password');
    $<HTMLButtonElement>('button[type=submit]')!.click();
    await stable();

    const register = http.expectOne('/api/auth/register');
    expect(register.request.body).toEqual({ email: 'new.user@example.test', password: 'long-enough-password', website: '' });
    register.flush(session, { status: 201, statusText: 'Created' });
    await stable();

    const list = http.expectOne('/api/tasks');
    expect(list.request.headers.has('Authorization')).toBe(false);
    list.flush(tasks);
    await stable();

    expect(location.pathname).toBe('/board');
    expect($$('app-task-card').length).toBe(2);
    expect(text()).toContain('Prepare release');
  });

  it('requires the Turnstile human check on sign-up when the server has it switched on', async () => {
    let solve: (token: string) => void = () => undefined;
    const reset = vi.fn();
    window.turnstile = {
      render: (_container, options) => {
        solve = options.callback;
        return 'widget-1';
      },
      reset,
      remove: vi.fn()
    };
    try {
      await start('/login', false);
      $<HTMLButtonElement>('.auth-switch')!.click();
      http.expectOne('/api/auth/human-check').flush({ siteKey: 'site-key' });
      await stable();
      expect(text()).toContain('Sign-up is protected by Cloudflare Turnstile.');
      type('#email', 'new.user@example.test');
      type('#password', 'long-enough-password');
      type('#confirm-password', 'long-enough-password');

      $<HTMLButtonElement>('button[type=submit]')!.click();
      await stable();
      http.expectNone('/api/auth/register');
      expect($('.error')?.textContent).toContain('confirm below that you are human');

      solve('token-from-cloudflare');
      $<HTMLButtonElement>('button[type=submit]')!.click();
      await stable();
      const register = http.expectOne('/api/auth/register');
      expect(register.request.body.captchaToken).toBe('token-from-cloudflare');
      register.flush({ error: 'Please complete the human check and try again.' }, { status: 422, statusText: 'Unprocessable Content' });
      await stable();
      expect(reset).toHaveBeenCalledWith('widget-1');
      expect($('.error')?.textContent).toContain('confirm below that you are human');
    } finally {
      delete window.turnstile;
    }
  });

  it('moves a task to the next column and records it in the activity log', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush(tasks);
    await stable();

    $<HTMLButtonElement>('button[aria-label="Move to In progress: Prepare release"]')!.click();
    await stable();
    http.expectOne('/api/tasks/t-1/status').flush({ ...tasks[0], status: 'IN_PROGRESS' });
    await stable();

    const inProgress = $('.lane-in_progress')!;
    expect(inProgress.textContent).toContain('Prepare release');
    expect($('.activity-count')?.textContent?.trim()).toBe('1');
  });

  it('shows due dates on the calendar day they were set, in any time zone', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush([{ ...tasks[0], dueDate: '2027-01-15' }]);
    await stable();
    // Formatting a local date in UTC used to show "Jan 14" for everyone east of Greenwich.
    expect($('app-task-card')?.textContent).toContain('Jan 15');
  });

  it('asks for confirmation before deleting, and Escape cancels', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush(tasks);
    await stable();

    $<HTMLButtonElement>('button[aria-label="Delete Review launch"]')!.click();
    await stable();
    const dialog = $('[role=alertdialog]')!;
    expect(dialog.textContent).toContain('Review launch');
    expect(document.activeElement?.textContent).toContain('Keep task');

    dialog.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    await stable();
    expect($('[role=alertdialog]')).toBeNull();
    http.expectNone('/api/tasks/t-2');

    $<HTMLButtonElement>('button[aria-label="Delete Review launch"]')!.click();
    await stable();
    $<HTMLButtonElement>('.danger')!.click();
    await stable();
    http.expectOne('/api/tasks/t-2').flush(null, { status: 204, statusText: 'No Content' });
    await stable();
    expect(text()).not.toContain('Review launch');
  });

  it('switches the whole interface to German and back, including the tab title', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush(tasks);
    await stable();
    expect(document.title).toBe('Board | Taskflow');

    chooseLanguage('de');
    await stable();
    expect(document.documentElement.lang).toBe('de');
    expect(text()).toContain('Fortschritt sichtbar machen.');
    expect(text()).toContain('Hohe Priorität');
    expect($('button[aria-label="Nach „In Arbeit“ verschieben: Prepare release"]')).not.toBeNull();

    chooseLanguage('en');
    await stable();
    expect(text()).toContain('Make progress visible.');
  });

  it('offers French, Italian, Spanish and Hindi, including dates and aria labels', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush(tasks);
    await stable();
    const picker = $<HTMLSelectElement>('.topbar .lang-toggle')!;
    expect([...picker.options].map(option => option.value)).toEqual(['en', 'de', 'fr', 'it', 'es', 'hi']);
    expect(picker.closest('label')!.querySelector('.sr-only')!.textContent).toBe('Language');

    chooseLanguage('fr');
    await stable();
    expect(document.documentElement.lang).toBe('fr');
    expect(document.title).toBe('Tableau | Taskflow');
    expect(text()).toContain('Rendez les progrès visibles.');
    expect($('button[aria-label="Passer à « En cours » : Prepare release"]')).not.toBeNull();

    chooseLanguage('it');
    await stable();
    expect(text()).toContain('Rendi visibili i progressi.');

    chooseLanguage('es');
    await stable();
    expect(text()).toContain('Haz visible el progreso.');

    chooseLanguage('hi');
    await stable();
    expect(text()).toContain('प्रगति को दिखने दें।');
    expect($<HTMLSelectElement>('.topbar .lang-toggle')!.value).toBe('hi');
  });

  it('signs out through the server, which clears the session cookie', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush(tasks);
    await stable();
    const signOut = $$('button').find(button => button.textContent?.trim() === 'Sign out')!;
    signOut.click();
    const logout = http.expectOne('/api/auth/logout');
    expect(logout.request.method).toBe('POST');
    logout.flush(null, { status: 204, statusText: 'No Content' });
    await stable();
    expect(location.pathname).toBe('/login');
  });

  it('signs the user out and explains why when the session expires', async () => {
    await start('/board', true);
    http.expectOne('/api/tasks').flush({}, { status: 401, statusText: 'Unauthorized' });
    await stable();
    expect(location.pathname).toBe('/login');
    expect($('.notice')?.textContent).toContain('Your session expired');
  });
});
