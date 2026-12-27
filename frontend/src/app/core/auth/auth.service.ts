import { Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { environment } from '../../../environments/environment';
import { hasRealmRole } from './realm-roles';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak({
    url: environment.keycloakUrl,
    realm: environment.keycloakRealm,
    clientId: environment.keycloakClientId,
  });
  private initialization?: Promise<void>;

  readonly isAuthenticated = signal(false);
  readonly isClient = signal(false);
  readonly isOrganizer = signal(false);
  readonly isAdmin = signal(false);
  readonly username = signal<string | null>(null);
  readonly error = signal<string | null>(null);

  initialize(): Promise<void> {
    if (!this.initialization) {
      this.initialization = this.keycloak
        .init({
          onLoad: 'check-sso',
          pkceMethod: 'S256',
          checkLoginIframe: false,
          silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
        })
        .then((authenticated) => this.updateState(authenticated))
        .catch(() => {
          this.error.set('Le service de connexion est momentanément indisponible.');
          this.initialization = undefined;
        });
    }
    return this.initialization;
  }

  async login(): Promise<void> {
    await this.initialize();
    if (this.error()) {
      throw new Error(this.error() ?? 'Connexion indisponible.');
    }
    await this.keycloak.login({ redirectUri: window.location.href });
  }

  async logout(): Promise<void> {
    await this.keycloak.logout({ redirectUri: window.location.origin });
  }

  async accessToken(): Promise<string | null> {
    await this.initialize();
    if (!this.keycloak.authenticated) {
      return null;
    }
    await this.keycloak.updateToken(30);
    this.updateState(true);
    return this.keycloak.token ?? null;
  }

  private updateState(authenticated: boolean): void {
    const realmAccess: unknown = this.keycloak.tokenParsed?.['realm_access'];
    this.isAuthenticated.set(authenticated);
    this.isClient.set(authenticated && hasRealmRole(realmAccess, 'CLIENT'));
    this.isOrganizer.set(authenticated && hasRealmRole(realmAccess, 'ORGANIZER'));
    this.isAdmin.set(authenticated && hasRealmRole(realmAccess, 'ADMIN'));
    this.username.set(
      authenticated
        ? this.keycloak.tokenParsed?.['preferred_username'] ??
            this.keycloak.tokenParsed?.['name'] ??
            null
        : null,
    );
    this.error.set(null);
  }
}
