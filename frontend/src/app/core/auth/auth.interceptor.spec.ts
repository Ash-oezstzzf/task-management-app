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

  beforeEach(() => {
    sessionStorage.setItem('task-token', 'secret-token');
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
  });

  afterEach(() => {
    backend.verify();
    sessionStorage.clear();
  });

  it('only treats same-origin, non-auth API paths as API requests', () => {
    expect(isApiRequest('/api/tasks')).toBe(true);
    expect(isApiRequest('/api/auth/login')).toBe(false);
    expect(isApiRequest('https://evil.example/api/tasks')).toBe(false);
    expect(isApiRequest('//evil.example/api/tasks')).toBe(false);
  });

  it('adds the bearer token to API requests', () => {
    http.get('/api/tasks').subscribe();
    expect(backend.expectOne('/api/tasks').request.headers.get('Authorization')).toBe('Bearer secret-token');
  });

  it('never sends the token to the auth endpoints or to another host', () => {
    http.post('/api/auth/login', {}).subscribe();
    http.get('https://other.example/api/tasks').subscribe();
    expect(backend.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
    expect(backend.expectOne('https://other.example/api/tasks').request.headers.has('Authorization')).toBe(false);
  });

  it('signs out and redirects to sign-in with a reason when the session has expired', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    http.get('/api/tasks').subscribe({ error: () => undefined });
    backend.expectOne('/api/tasks').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.isAuthenticated()).toBe(false);
    expect(sessionStorage.getItem('task-token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { reason: 'expired' } });
  });

  it('leaves the session alone for other errors', () => {
    http.get('/api/tasks').subscribe({ error: () => undefined });
    backend.expectOne('/api/tasks').flush({}, { status: 500, statusText: 'Server Error' });
    expect(auth.isAuthenticated()).toBe(true);
  });
});
