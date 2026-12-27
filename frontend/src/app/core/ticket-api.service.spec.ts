import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TicketApiService } from './ticket-api.service';

describe('TicketApiService', () => {
  let api: TicketApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(TicketApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('posts the scanned ticket code to the protected validation endpoint', () => {
    api.validate('TKT/123').subscribe((response) => {
      expect(response.result).toBe('VALIDATED');
    });

    const request = http.expectOne('/api/v1/tickets/TKT%2F123/validate');
    expect(request.request.method).toBe('POST');
    request.flush({ ticketCode: 'TKT/123', result: 'VALIDATED', message: 'Billet accepté.' });
  });
});
