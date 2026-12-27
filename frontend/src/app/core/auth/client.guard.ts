import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const clientGuard: CanActivateFn = async () => {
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
  if (auth.isClient()) {
    return true;
  }

  auth.error.set('Cet espace est réservé aux clients.');
  return router.parseUrl('/');
};
