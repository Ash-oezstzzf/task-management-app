import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from './auth.service';

describe('AuthService.startDemo', () => {
  let auth: AuthService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()]
    });
    auth = TestBed.inject(AuthService);
    backend = TestBed.inject(HttpTestingController);
  });

  it('signs in to the throwaway account the server creates', async () => {
    const started = auth.startDemo();
    const request = backend.expectOne('/api/auth/demo');
    expect(request.request.method).toBe('POST');
    request.flush({ email: 'demo-1a2b@demo.invalid', role: 'USER', expiresAt: '2030-01-01T00:00:00Z' });
    expect(await started).toEqual({ ok: true });
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.session()?.email).toBe('demo-1a2b@demo.invalid');
  });

  it('explains a rate limit and stays signed out', async () => {
    const started = auth.startDemo();
    backend.expectOne('/api/auth/demo').flush({}, { status: 429, statusText: 'Too Many Requests' });
    expect(await started).toEqual({ ok: false, message: 'auth.err.tooMany' });
    expect(auth.isAuthenticated()).toBe(false);
  });

  it('shows a general message for other failures', async () => {
    const started = auth.startDemo();
    backend.expectOne('/api/auth/demo').flush({}, { status: 500, statusText: 'Server Error' });
    expect(await started).toEqual({ ok: false, message: 'auth.err.demo' });
  });
});

describe('AuthService email codes', () => {
  let auth: AuthService;
  let backend: HttpTestingController;
  const session = { email: 'ada@example.com', role: 'USER', expiresAt: '2030-01-01T00:00:00Z' };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()]
    });
    auth = TestBed.inject(AuthService);
    backend = TestBed.inject(HttpTestingController);
  });

  it('waits for the emailed code when sign-up answers 202', async () => {
    const result = auth.authenticate('register', 'ada@example.com', 'correct-horse-battery');
    backend.expectOne('/api/auth/register').flush({ email: 'ada@example.com', verificationRequired: true }, { status: 202, statusText: 'Accepted' });
    expect(await result).toEqual({ ok: true, needsCode: true });
    expect(auth.isAuthenticated()).toBe(false);
  });

  it('asks for the code when an unconfirmed account signs in', async () => {
    const result = auth.authenticate('login', 'ada@example.com', 'correct-horse-battery');
    backend.expectOne('/api/auth/login').flush({ reason: 'EMAIL_NOT_VERIFIED' }, { status: 403, statusText: 'Forbidden' });
    expect(await result).toEqual({ ok: false, message: 'auth.err.notVerified', needsCode: true });
  });

  it('signs in with the right code', async () => {
    const result = auth.verifyEmail(' ada@example.com ', '123456');
    const request = backend.expectOne('/api/auth/verify-email');
    expect(request.request.body).toEqual({ email: 'ada@example.com', code: '123456' });
    request.flush(session);
    expect(await result).toEqual({ ok: true });
    expect(auth.isAuthenticated()).toBe(true);
  });

  it('tells a wrong code from a used-up one', async () => {
    const wrong = auth.resetPassword('ada@example.com', '000000', 'a-brand-new-passphrase');
    backend.expectOne('/api/auth/password/reset').flush({ reason: 'CODE_WRONG' }, { status: 400, statusText: 'Bad Request' });
    expect(await wrong).toEqual({ ok: false, message: 'auth.err.codeWrong' });

    const expired = auth.verifyEmail('ada@example.com', '000000');
    backend.expectOne('/api/auth/verify-email').flush({ reason: 'CODE_EXPIRED' }, { status: 400, statusText: 'Bad Request' });
    expect(await expired).toEqual({ ok: false, message: 'auth.err.codeExpired' });
  });

  it('refuses throwaway inboxes at sign-up with their own message', async () => {
    const result = auth.authenticate('register', 'x@mailinator.com', 'correct-horse-battery');
    backend.expectOne('/api/auth/register').flush({ reason: 'EMAIL_DISPOSABLE' }, { status: 400, statusText: 'Bad Request' });
    expect(await result).toEqual({ ok: false, message: 'auth.err.disposable' });
  });

  it('asks for a reset code', async () => {
    const result = auth.forgotPassword('ada@example.com');
    backend.expectOne('/api/auth/password/forgot').flush(null, { status: 202, statusText: 'Accepted' });
    expect(await result).toEqual({ ok: true });
  });
});

describe('AuthService account security', () => {
  let auth: AuthService;
  let backend: HttpTestingController;
  const session = { email: 'ada@example.com', role: 'USER', expiresAt: '2030-01-01T00:00:00Z' };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()]
    });
    auth = TestBed.inject(AuthService);
    backend = TestBed.inject(HttpTestingController);
  });

  it('changes the password and keeps the fresh session for this device', async () => {
    const result = auth.changePassword('old-password-123', 'a-brand-new-passphrase');
    const request = backend.expectOne('/api/account/password');
    expect(request.request.body).toEqual({ currentPassword: 'old-password-123', newPassword: 'a-brand-new-passphrase' });
    request.flush(session);
    expect(await result).toEqual({ ok: true });
    expect(auth.session()?.email).toBe('ada@example.com');
  });

  it('explains a wrong current password and a breached new one', async () => {
    const wrong = auth.changePassword('nope', 'a-brand-new-passphrase');
    backend.expectOne('/api/account/password').flush({ reason: 'CURRENT_PASSWORD_WRONG' }, { status: 400, statusText: 'Bad Request' });
    expect(await wrong).toEqual({ ok: false, message: 'auth.err.currentWrong' });

    const breached = auth.changePassword('old-password-123', 'password123456');
    backend.expectOne('/api/account/password').flush({ reason: 'PASSWORD_BREACHED' }, { status: 400, statusText: 'Bad Request' });
    expect(await breached).toEqual({ ok: false, message: 'auth.err.breached' });
  });

  it('refuses a breached password at sign-up', async () => {
    const result = auth.authenticate('register', 'ada@example.com', 'password123456');
    backend.expectOne('/api/auth/register').flush({ reason: 'PASSWORD_BREACHED' }, { status: 400, statusText: 'Bad Request' });
    expect(await result).toEqual({ ok: false, message: 'auth.err.breached' });
  });

  it('signs out everywhere, and counts an already ended session as done', async () => {
    auth['_session'].set(session as never);
    const first = auth.signOutEverywhere();
    backend.expectOne('/api/account/sign-out-everywhere').flush(null, { status: 204, statusText: 'No Content' });
    expect(await first).toBe(true);
    expect(auth.isAuthenticated()).toBe(false);

    const again = auth.signOutEverywhere();
    backend.expectOne('/api/account/sign-out-everywhere').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(await again).toBe(true);
  });

  it('stays signed in when the server cannot be reached', async () => {
    auth['_session'].set(session as never);
    const result = auth.signOutEverywhere();
    backend.expectOne('/api/account/sign-out-everywhere').error(new ProgressEvent('error'));
    expect(await result).toBe(false);
    expect(auth.isAuthenticated()).toBe(true);
  });
});
