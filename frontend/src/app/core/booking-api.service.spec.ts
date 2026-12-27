import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { BookingApiService } from './booking-api.service';
import { CreateBookingRequest } from './models';

describe('BookingApiService', () => {
  let api: BookingApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(BookingApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates a booking with its selected tier and idempotency key', () => {
    const booking: CreateBookingRequest = {
      eventId: 7,
      quantity: 2,
      ticketTierId: 3,
      idempotencyKey: 'request-123',
    };

    api.create(booking).subscribe();

    const request = http.expectOne('/api/v1/bookings');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(booking);
    request.flush({ id: 9, bookingReference: 'BK-123' });
  });

  it('loads the signed-in customer bookings', () => {
    api.mine().subscribe();

    const request = http.expectOne('/api/v1/bookings/me');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('looks up a reservation by URL-encoded reference', () => {
    api.byReference('BK/ABC 123').subscribe();

    const request = http.expectOne('/api/v1/bookings/reference/BK%2FABC%20123');
    expect(request.request.method).toBe('GET');
    request.flush({ id: 4, bookingReference: 'BK/ABC 123' });
  });
});
