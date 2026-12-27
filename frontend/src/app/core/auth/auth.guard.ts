import { CanActivateFn } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  await auth.initialize();
  if (auth.isAuthenticated()) {
    return true;
  }
  try {
    await auth.login();
  } catch (error) {
    auth.error.set(error instanceof Error ? error.message : 'La connexion est indisponible.');
  }
  return false;
};
