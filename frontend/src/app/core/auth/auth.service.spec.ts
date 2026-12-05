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
