import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PaymentApiService } from './payment-api.service';

describe('PaymentApiService', () => {
  let api: PaymentApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(PaymentApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('starts a demo payment without sending a client-controlled amount or result', () => {
    api.simulate('BK-12345678').subscribe();

    const request = http.expectOne('/api/v1/payments/BK-12345678/simulate');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush({
      paymentId: 'payment-1',
      bookingReference: 'BK-12345678',
      amount: 100,
      currency: 'MAD',
      status: 'SIMULATED',
      mode: 'DEMO',
    });
  });
});
