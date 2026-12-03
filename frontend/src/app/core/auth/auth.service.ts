import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

const TOKEN_KEY = 'task-token';

export type AuthMode = 'login' | 'register';

/** Result of a sign-in or registration attempt. */
export type AuthResult = { ok: true } | { ok: false; message: string };

/**
 * Holds the session token as a signal.
 * Security note: the token lives in sessionStorage (cleared when the tab closes) and is only ever
 * attached to same-origin /api requests by the auth interceptor. Phase 4 of the modernization moves
 * it to an HttpOnly cookie so script code cannot read it at all.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly _token = signal<string | null>(sessionStorage.getItem(TOKEN_KEY));

  readonly token = this._token.asReadonly();
  readonly isAuthenticated = computed(() => this._token() !== null);

  async authenticate(mode: AuthMode, email: string, password: string): Promise<AuthResult> {
    try {
      const response = await firstValueFrom(
        this.http.post<{ token: string }>(`/api/auth/${mode}`, { email: email.trim(), password })
      );
      sessionStorage.setItem(TOKEN_KEY, response.token);
      this._token.set(response.token);
      return { ok: true };
    } catch (error) {
      return { ok: false, message: authErrorMessage(error, mode) };
    }
  }

  signOut(): void {
    sessionStorage.removeItem(TOKEN_KEY);
    this._token.set(null);
  }
}

/** Maps API errors to messages that do not reveal whether an account exists (except on register). */
export function authErrorMessage(error: unknown, mode: AuthMode): string {
  const status = error instanceof HttpErrorResponse ? error.status : 0;
  switch (status) {
    case 429:
      return 'Too many attempts. Wait a minute and try again.';
    case 409:
      return 'An account already uses that email. Try signing in.';
    case 400:
      return 'Enter a valid email and a password of 12 to 72 characters.';
    case 0:
      return 'The server could not be reached. Check your connection and try again.';
    default:
      return mode === 'login' ? 'Email or password is incorrect.' : 'The account could not be created. Please try again.';
  }
}
