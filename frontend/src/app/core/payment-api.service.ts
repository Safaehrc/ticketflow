import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { PaymentResult } from './models';

@Injectable({ providedIn: 'root' })
export class PaymentApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/v1/payments`;

  simulate(bookingReference: string): Observable<PaymentResult> {
    return this.http.post<PaymentResult>(
      `${this.url}/${encodeURIComponent(bookingReference)}/simulate`,
      {},
    );
  }
}
