import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  AdminConfigMessage,
  Booking,
  CustomerProfile,
  CustomerRequest,
  Notification,
  PageResponse,
  Ticket,
} from './models';

export interface AdminListFilters {
  q?: string;
  status?: string;
  channel?: string;
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly customerUrl = `${environment.apiBaseUrl}/customers`;

  customers(filters: AdminListFilters = {}): Observable<PageResponse<CustomerProfile>> {
    return this.http.get<PageResponse<CustomerProfile>>(this.customerUrl, { params: this.listParams(filters) });
  }

  customer(id: number): Observable<CustomerProfile> {
    return this.http.get<CustomerProfile>(`${this.customerUrl}/${id}`);
  }

  createCustomer(request: CustomerRequest): Observable<CustomerProfile> {
    return this.http.post<CustomerProfile>(this.customerUrl, request);
  }

  updateCustomer(id: number, request: CustomerRequest): Observable<CustomerProfile> {
    return this.http.put<CustomerProfile>(`${this.customerUrl}/${id}`, request);
  }

  deleteCustomer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.customerUrl}/${id}`);
  }

  tickets(filters: AdminListFilters = {}): Observable<PageResponse<Ticket>> {
    return this.http.get<PageResponse<Ticket>>(`${environment.apiBaseUrl}/v1/tickets`, {
      params: this.listParams(filters),
    });
  }

  ticketByBookingReference(reference: string): Observable<Ticket> {
    return this.http.get<Ticket>(
      `${environment.apiBaseUrl}/v1/tickets/booking/${encodeURIComponent(reference)}`,
    );
  }

  bookings(filters: AdminListFilters = {}): Observable<PageResponse<Booking>> {
    return this.http.get<PageResponse<Booking>>(`${environment.apiBaseUrl}/v1/bookings/admin`, {
      params: this.listParams(filters),
    });
  }

  notifications(filters: AdminListFilters = {}): Observable<PageResponse<Notification>> {
    let params = this.listParams(filters);
    if (filters.channel) {
      params = params.set('channel', filters.channel);
    }
    return this.http.get<PageResponse<Notification>>(`${environment.apiBaseUrl}/notifications`, { params });
  }

  notification(id: number): Observable<Notification> {
    return this.http.get<Notification>(`${environment.apiBaseUrl}/notifications/${id}`);
  }

  configMessage(): Observable<AdminConfigMessage> {
    return this.http.get<AdminConfigMessage>(`${environment.apiBaseUrl}/config/message`);
  }

  updateConfigMessage(message: string): Observable<AdminConfigMessage> {
    return this.http.put<AdminConfigMessage>(`${environment.apiBaseUrl}/config/message`, { message });
  }

  private listParams(filters: AdminListFilters): HttpParams {
    let params = new HttpParams()
      .set('page', filters.page ?? 0)
      .set('size', filters.size ?? 10);
    if (filters.q?.trim()) {
      params = params.set('q', filters.q.trim());
    }
    if (filters.status) {
      params = params.set('status', filters.status);
    }
    return params;
  }
}
