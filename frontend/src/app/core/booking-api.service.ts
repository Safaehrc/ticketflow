import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Booking, CreateBookingRequest } from './models';

@Injectable({ providedIn: 'root' })
export class BookingApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/v1/bookings`;

  mine(): Observable<Booking[]> {
    return this.http.get<Booking[]>(`${this.baseUrl}/me`);
  }

  create(request: CreateBookingRequest): Observable<Booking> {
    return this.http.post<Booking>(this.baseUrl, request);
  }

  confirm(id: number): Observable<Booking> {
    return this.http.post<Booking>(`${this.baseUrl}/${id}/confirm`, {});
  }

  cancel(id: number): Observable<Booking> {
    return this.http.post<Booking>(`${this.baseUrl}/${id}/cancel`, {});
  }

  byReference(reference: string): Observable<Booking> {
    return this.http.get<Booking>(`${this.baseUrl}/reference/${encodeURIComponent(reference)}`);
  }
}
