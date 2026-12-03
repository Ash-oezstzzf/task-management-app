import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { authInterceptor, isApiRequest } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: AuthService;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting()
      ]
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    const restored = auth.restore();
    backend.expectOne('/api/auth/session').flush({ email: 'a@example.test', role: 'USER', expiresAt: '2030-01-01T00:00:00Z' });
    await restored;
  });

  afterEach(() => backend.verify());

  it('only treats same-origin, non-auth API paths as API requests', () => {
    expect(isApiRequest('/api/tasks')).toBe(true);
    expect(isApiRequest('/api/auth/login')).toBe(false);
    expect(isApiRequest('https://evil.example/api/tasks')).toBe(false);
    expect(isApiRequest('//evil.example/api/tasks')).toBe(false);
  });

  it('never adds credentials itself: the browser sends the HttpOnly cookie', () => {
    http.get('/api/tasks').subscribe();
    expect(backend.expectOne('/api/tasks').request.headers.has('Authorization')).toBe(false);
  });

  it('signs out and redirects to sign-in with a reason when the session has expired', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http.get('/api/tasks').subscribe({ error: () => undefined });
    backend.expectOne('/api/tasks').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { reason: 'expired' } });
  });

  it('treats a 401 from sign-in as a wrong password, not an expired session', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    backend.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(navigate).not.toHaveBeenCalled();
  });

  it('leaves the session alone for other errors', () => {
    http.get('/api/tasks').subscribe({ error: () => undefined });
    backend.expectOne('/api/tasks').flush({}, { status: 500, statusText: 'Server Error' });
    expect(auth.isAuthenticated()).toBe(true);
  });
});
