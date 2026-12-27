import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { TicketValidationResponse } from './models';

@Injectable({ providedIn: 'root' })
export class TicketApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/v1/tickets`;

  validate(ticketCode: string): Observable<TicketValidationResponse> {
    return this.http.post<TicketValidationResponse>(
      `${this.baseUrl}/${encodeURIComponent(ticketCode)}/validate`,
      {},
    );
  }
}
