import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AssistantApiService } from './assistant-api.service';

describe('AssistantApiService', () => {
  let api: AssistantApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AssistantApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends authenticated chat requests to the assistant API', () => {
    api.chat('Des concerts à Rabat ?').subscribe();

    const request = http.expectOne('/api/v1/assistant/chat');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ message: 'Des concerts à Rabat ?' });
    request.flush({ answer: 'Voici des événements.' });
  });
});
