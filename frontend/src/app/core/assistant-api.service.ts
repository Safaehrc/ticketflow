import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface AssistantReply {
  answer: string;
}

@Injectable({ providedIn: 'root' })
export class AssistantApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/v1/assistant`;

  chat(message: string): Observable<AssistantReply> {
    return this.http.post<AssistantReply>(`${this.baseUrl}/chat`, { message });
  }
}
