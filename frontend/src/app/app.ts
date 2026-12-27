import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { apiErrorMessage } from './core/api-error';
import { AccountApiService } from './core/account-api.service';
import { AuthService } from './core/auth/auth.service';
import { Notification } from './core/models';

@Component({
  selector: 'app-root',
  imports: [DatePipe, RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly accountApi = inject(AccountApiService);
  protected readonly year = new Date().getFullYear();
  protected readonly notifications = signal<Notification[]>([]);
  protected readonly notificationsOpen = signal(false);
  protected readonly notificationsLoading = signal(false);
  protected readonly notificationsError = signal<string | null>(null);

  ngOnInit(): void {
    void this.auth.initialize().then(() => {
      if (this.auth.isClient()) {
        this.loadNotifications();
      }
    });
  }

  protected async login(): Promise<void> {
    try {
      await this.auth.login();
    } catch (error) {
      this.auth.error.set(error instanceof Error ? error.message : 'La connexion est indisponible.');
    }
  }

  protected async logout(): Promise<void> {
    try {
      await this.auth.logout();
    } catch (error) {
      this.auth.error.set(error instanceof Error ? error.message : 'La déconnexion a échoué.');
    }
  }

  protected toggleNotifications(): void {
    if (this.notificationsOpen()) {
      this.closeNotifications();
      return;
    }

    this.notificationsOpen.set(true);
    this.loadNotifications();
  }

  private loadNotifications(): void {
    this.notificationsLoading.set(true);
    this.notificationsError.set(null);
    this.accountApi.myNotifications().subscribe({
      next: (notifications) => {
        this.notifications.set([...notifications].sort((a, b) => b.createdAt.localeCompare(a.createdAt)));
        this.notificationsLoading.set(false);
      },
      error: (error: unknown) => {
        this.notificationsError.set(apiErrorMessage(error, 'Impossible de charger vos notifications.'));
        this.notificationsLoading.set(false);
      },
    });
  }

  protected closeNotifications(): void {
    this.notificationsOpen.set(false);
  }

  protected formatNotificationContent(content: string): string {
    return content.replaceAll('€', 'MAD');
  }
}
