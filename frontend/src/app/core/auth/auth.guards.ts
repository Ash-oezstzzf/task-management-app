import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Workspace routes: signed-in users only; everyone else goes to the sign-in page. */
export const signedInGuard: CanMatchFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.restore();
  return auth.isAuthenticated() || router.createUrlTree(['/login']);
};

/** Sign-in page: already signed-in users go straight to the board. */
export const signedOutGuard: CanMatchFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.restore();
  return !auth.isAuthenticated() || router.createUrlTree(['/board']);
};
