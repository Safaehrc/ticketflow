import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const organizerGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  await auth.initialize();
  if (!auth.isAuthenticated()) {
    try {
      await auth.login();
    } catch (error) {
      auth.error.set(error instanceof Error ? error.message : 'La connexion est indisponible.');
    }
    return false;
  }
  if (auth.isOrganizer() || auth.isAdmin()) {
    return true;
  }

  auth.error.set('Cette page est réservée aux organisateurs.');
  return router.parseUrl('/');
};
