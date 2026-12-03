import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Same-origin API calls outside /api/auth (whose 401s mean "wrong password", not "session expired"). */
export function isApiRequest(url: string): boolean {
  return url.startsWith('/api/') && !url.startsWith('/api/auth/');
}

/**
 * Turns a 401 from the API (expired or invalid session cookie) into a clean sign-out with a redirect to the
 * sign-in page. The cookie itself is sent by the browser; no credentials are added here.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && isApiRequest(req.url)) {
        auth.forget();
        void router.navigate(['/login'], { queryParams: { reason: 'expired' } });
      }
      return throwError(() => error);
    })
  );
};
