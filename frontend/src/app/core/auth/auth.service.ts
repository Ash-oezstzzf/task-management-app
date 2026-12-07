import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { TranslationKey } from '../i18n/en';

export type AuthMode = 'login' | 'register';

/** What the app knows about the signed-in user. The token itself is never visible to scripts. */
export interface Session {
  email: string;
  role: 'USER' | 'ADMIN';
  expiresAt: string;
}

/**
 * Result of a sign-in, registration or code attempt. needsCode: the account waits for the code we emailed
 * (after sign-up, or when signing in to an account that was never confirmed).
 */
export type AuthResult = { ok: true; needsCode?: boolean } | { ok: false; message: TranslationKey; needsCode?: boolean };

/**
 * Holds the current session as a signal.
 * Security note: the server keeps the session token in an HttpOnly, Secure, SameSite=Strict cookie, so
 * neither this code nor an injected script can read it, and nothing is kept in local or session storage.
 * Requests that change data carry the CSRF token (Angular's HttpClient sends X-XSRF-TOKEN automatically).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly _session = signal<Session | null>(null);
  private restored: Promise<void> | null = null;

  readonly session = this._session.asReadonly();
  readonly isAuthenticated = computed(() => this._session() !== null);

  /** Asks the server once whether the browser has a valid session (used by the route guards). */
  restore(): Promise<void> {
    this.restored ??= firstValueFrom(this.http.get<Session | null>('/api/auth/session')).then(
      session => this._session.set(session ?? null),
      () => this._session.set(null)
    );
    return this.restored;
  }

  async authenticate(mode: AuthMode, email: string, password: string, website = '', captchaToken: string | null = null): Promise<AuthResult> {
    const body =
      mode === 'register'
        ? { email: email.trim(), password, website, ...(captchaToken ? { captchaToken } : {}) }
        : { email: email.trim(), password };
    try {
      const response = await firstValueFrom(this.http.post<Session>(`/api/auth/${mode}`, body, { observe: 'response' }));
      // 202: the account exists but waits for the code we just emailed; nobody is signed in yet.
      if (response.status === 202) return { ok: true, needsCode: true };
      this.signedIn(response.body);
      return { ok: true };
    } catch (error) {
      const message = authErrorMessage(error, mode);
      return message === 'auth.err.notVerified' ? { ok: false, message, needsCode: true } : { ok: false, message };
    }
  }

  /** The code from the sign-up email: confirms the address and signs in. */
  verifyEmail(email: string, code: string): Promise<AuthResult> {
    return this.signInWith('/api/auth/verify-email', { email: email.trim(), code });
  }

  /** The code from the reset email plus the new password: saves it and signs in. */
  resetPassword(email: string, code: string, password: string): Promise<AuthResult> {
    return this.signInWith('/api/auth/password/reset', { email: email.trim(), code, password });
  }

  /** Asks for a new sign-up code. The server answers alike for every address, so only failures matter. */
  resendCode(email: string): Promise<AuthResult> {
    return this.requestCode('/api/auth/verify-email/resend', email);
  }

  /** Asks for a password reset code (sent only if the address has an account; the answer never says). */
  forgotPassword(email: string): Promise<AuthResult> {
    return this.requestCode('/api/auth/password/forgot', email);
  }

  private async requestCode(url: string, email: string): Promise<AuthResult> {
    try {
      await firstValueFrom(this.http.post<void>(url, { email: email.trim() }));
      return { ok: true };
    } catch (error) {
      return { ok: false, message: authErrorMessage(error, 'login') };
    }
  }

  private async signInWith(url: string, body: object): Promise<AuthResult> {
    try {
      this.signedIn(await firstValueFrom(this.http.post<Session>(url, body)));
      return { ok: true };
    } catch (error) {
      return { ok: false, message: authErrorMessage(error, 'login') };
    }
  }

  private signedIn(session: Session | null): void {
    this._session.set(session);
    this.restored = Promise.resolve();
  }

  /** "Try the demo": the server creates a throwaway account and signs this browser in to it. */
  async startDemo(): Promise<AuthResult> {
    try {
      const session = await firstValueFrom(this.http.post<Session>('/api/auth/demo', null));
      this._session.set(session);
      this.restored = Promise.resolve();
      return { ok: true };
    } catch (error) {
      const status = error instanceof HttpErrorResponse ? error.status : -1;
      return { ok: false, message: status === 429 ? 'auth.err.tooMany' : status === 0 ? 'auth.err.offline' : 'auth.err.demo' };
    }
  }

  /**
   * Changes the password while signed in. The server signs out every other device and puts a fresh session
   * on this one.
   */
  async changePassword(currentPassword: string, newPassword: string): Promise<AuthResult> {
    try {
      this.signedIn(await firstValueFrom(this.http.post<Session>('/api/account/password', { currentPassword, newPassword })));
      return { ok: true };
    } catch (error) {
      return { ok: false, message: authErrorMessage(error, 'change') };
    }
  }

  /** Ends every session of this account, on every device, including this one. False if the server was not reached. */
  async signOutEverywhere(): Promise<boolean> {
    try {
      await firstValueFrom(this.http.post<void>('/api/account/sign-out-everywhere', null));
    } catch (error) {
      // 401: this session had already ended, which is the outcome asked for.
      if (!(error instanceof HttpErrorResponse && error.status === 401)) return false;
    }
    this.forget();
    return true;
  }

  /** Ends the session on the server (which clears the cookie and stops it working) and locally. */
  async signOut(): Promise<void> {
    this.forget();
    try {
      await firstValueFrom(this.http.post<void>('/api/auth/logout', null));
    } catch {
      // The local session is gone either way; the token itself expires within the hour.
    }
  }

  /** Drops the local session without calling the server, e.g. after the server rejected the cookie. */
  forget(): void {
    this._session.set(null);
    this.restored = Promise.resolve();
  }
}

/** The server's machine-readable reasons for email and code problems, and what to show for each. */
const REASONS: Record<string, TranslationKey> = {
  EMAIL_DISPOSABLE: 'auth.err.disposable',
  EMAIL_NO_MAIL: 'auth.err.noMail',
  EMAIL_NOT_VERIFIED: 'auth.err.notVerified',
  CODE_WRONG: 'auth.err.codeWrong',
  CODE_EXPIRED: 'auth.err.codeExpired',
  EMAIL_CODES_OFF: 'auth.err.codesOff',
  PASSWORD_BREACHED: 'auth.err.breached',
  CURRENT_PASSWORD_WRONG: 'auth.err.currentWrong'
};

/** Maps API errors to messages that do not reveal whether an account exists (except on register). */
export function authErrorMessage(error: unknown, mode: AuthMode | 'change'): TranslationKey {
  const status = error instanceof HttpErrorResponse ? error.status : 0;
  const reason = error instanceof HttpErrorResponse ? (error.error as { reason?: unknown } | null)?.reason : undefined;
  if (typeof reason === 'string' && REASONS[reason]) return REASONS[reason];
  switch (status) {
    case 429:
      return 'auth.err.tooMany';
    case 409:
      return 'auth.err.exists';
    case 422:
      return 'auth.err.humanCheck';
    case 400:
      return 'auth.err.invalid';
    case 0:
      return 'auth.err.offline';
    default:
      return mode === 'change' ? 'auth.err.change' : mode === 'login' ? 'auth.err.login' : 'auth.err.register';
  }
}
