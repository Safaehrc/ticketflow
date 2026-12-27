import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  CreateEventRequest,
  EventCreationOptions,
  EventDetail,
  EventUpdateRequest,
  EventSummary,
  ManagedEvent,
  PageResponse,
} from './models';

export interface EventSearch {
  q?: string;
  city?: string;
  category?: string;
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class EventApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/v1/events`;

  search(filters: EventSearch = {}): Observable<PageResponse<EventSummary>> {
    let params = new HttpParams().set('page', filters.page ?? 0).set('size', filters.size ?? 12);
    for (const [key, value] of Object.entries(filters)) {
      if (key !== 'page' && key !== 'size' && value?.trim()) {
        params = params.set(key, value.trim());
      }
    }
    return this.http.get<PageResponse<EventSummary>>(this.baseUrl, { params });
  }

  get(id: number): Observable<EventDetail> {
    return this.http.get<EventDetail>(`${this.baseUrl}/${id}`);
  }

  creationOptions(): Observable<EventCreationOptions> {
    return this.http.get<EventCreationOptions>(`${this.baseUrl}/creation-options`);
  }

  create(request: CreateEventRequest): Observable<EventDetail> {
    return this.http.post<EventDetail>(this.baseUrl, request);
  }

  createCategory(name: string): Observable<{ id: number; name: string }> {
    return this.http.post<{ id: number; name: string }>(`${this.baseUrl}/categories`, { name });
  }

  createVenue(venue: { name: string; city: string; address: string; capacity: number }):
    Observable<{ id: number; name: string; city: string; address: string; capacity: number }> {
    return this.http.post<{ id: number; name: string; city: string; address: string; capacity: number }>(
      `${this.baseUrl}/venues`,
      venue,
    );
  }

  managed(): Observable<ManagedEvent[]> {
    return this.http.get<ManagedEvent[]>(`${this.baseUrl}/manage`);
  }

  update(id: number, request: EventUpdateRequest): Observable<ManagedEvent> {
    return this.http.put<ManagedEvent>(`${this.baseUrl}/${id}`, request);
  }

  publish(id: number): Observable<ManagedEvent> {
    return this.http.post<ManagedEvent>(`${this.baseUrl}/${id}/publish`, {});
  }

  unpublish(id: number): Observable<ManagedEvent> {
    return this.http.post<ManagedEvent>(`${this.baseUrl}/${id}/unpublish`, {});
  }

  cancel(id: number): Observable<ManagedEvent> {
    return this.http.post<ManagedEvent>(`${this.baseUrl}/${id}/cancel`, {});
  }
}
