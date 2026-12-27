import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { CustomerProfile, CustomerRequest, Notification, TelegramLink, Ticket } from './models';

@Injectable({ providedIn: 'root' })
export class AccountApiService {
  private readonly http = inject(HttpClient);
  private readonly customerUrl = `${environment.apiBaseUrl}/customers`;

  profile(): Observable<CustomerProfile> {
    return this.http.get<CustomerProfile>(`${this.customerUrl}/me`);
  }

  updateProfile(request: CustomerRequest): Observable<CustomerProfile> {
    return this.http.put<CustomerProfile>(`${this.customerUrl}/me`, request);
  }

  myTickets(): Observable<Ticket[]> {
    return this.http.get<Ticket[]>(`${environment.apiBaseUrl}/v1/tickets/me`);
  }

  reconcileMyTickets(): Observable<Ticket[]> {
    return this.http.post<Ticket[]>(`${environment.apiBaseUrl}/v1/tickets/me/reconcile`, {});
  }

  myNotifications(): Observable<Notification[]> {
    return this.http.get<Notification[]>(`${environment.apiBaseUrl}/notifications/me`);
  }

  createTelegramLink(): Observable<TelegramLink> {
    return this.http.post<TelegramLink>(`${environment.apiBaseUrl}/v1/assistant/telegram/link`, {});
  }

  unlinkTelegram(): Observable<void> {
    return this.http.delete<void>(`${environment.apiBaseUrl}/v1/assistant/telegram/link`);
  }
}
