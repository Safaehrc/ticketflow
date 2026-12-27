import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AdminApiService } from './admin-api.service';

describe('AdminApiService', () => {
  let api: AdminApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AdminApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('uses the admin customer, ticket, notification, and configuration routes', () => {
    api.customers().subscribe();
    const list = http.expectOne((request) => request.url === '/api/customers');
    expect(list.request.method).toBe('GET');
    expect(list.request.params.get('page')).toBe('0');
    expect(list.request.params.get('size')).toBe('10');
    list.flush({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 });

    api.customer(1).subscribe();
    const customerDetails = http.expectOne('/api/customers/1');
    expect(customerDetails.request.method).toBe('GET');
    customerDetails.flush({ id: 1 });

    const customer = { firstName: 'Ada', lastName: 'Lovelace', email: 'ada@example.com', phone: null };
    api.createCustomer(customer).subscribe();
    const create = http.expectOne('/api/customers');
    expect(create.request.method).toBe('POST');
    create.flush({ id: 1, ...customer });

    api.updateCustomer(1, customer).subscribe();
    const update = http.expectOne('/api/customers/1');
    expect(update.request.method).toBe('PUT');
    update.flush({ id: 1, ...customer });

    api.deleteCustomer(1).subscribe();
    const remove = http.expectOne('/api/customers/1');
    expect(remove.request.method).toBe('DELETE');
    remove.flush(null);

    api.tickets().subscribe();
    const tickets = http.expectOne((request) => request.url === '/api/v1/tickets');
    expect(tickets.request.method).toBe('GET');
    tickets.flush({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 });

    api.ticketByBookingReference('BK/ABC 123').subscribe();
    const ticket = http.expectOne('/api/v1/tickets/booking/BK%2FABC%20123');
    expect(ticket.request.method).toBe('GET');
    ticket.flush({ id: 'ticket-1', bookingReference: 'BK/ABC 123' });

    api.notifications().subscribe();
    const notifications = http.expectOne((request) => request.url === '/api/notifications');
    expect(notifications.request.method).toBe('GET');
    notifications.flush({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 });

    api.notification(7).subscribe();
    const notification = http.expectOne('/api/notifications/7');
    expect(notification.request.method).toBe('GET');
    notification.flush({ id: 7 });

    api.configMessage().subscribe();
    const config = http.expectOne('/api/config/message');
    expect(config.request.method).toBe('GET');
    config.flush({ message: 'Hello' });
  });

  it('loads all bookings from the admin-only bookings route', () => {
    api.bookings().subscribe();

    const request = http.expectOne((req) => req.url === '/api/v1/bookings/admin');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('page')).toBe('0');
    request.flush({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 });
  });

  it('sends search and filter parameters to paginated admin lists', () => {
    api.bookings({ q: 'Jazz', status: 'CONFIRMED', page: 2, size: 10 }).subscribe();
    const bookings = http.expectOne((req) => req.url === '/api/v1/bookings/admin');
    expect(bookings.request.params.get('q')).toBe('Jazz');
    expect(bookings.request.params.get('status')).toBe('CONFIRMED');
    expect(bookings.request.params.get('page')).toBe('2');
    bookings.flush({ content: [], page: 2, size: 10, totalElements: 0, totalPages: 0 });

    api.notifications({ q: 'e-mail', status: 'FAILED', channel: 'EMAIL' }).subscribe();
    const notifications = http.expectOne((req) => req.url === '/api/notifications');
    expect(notifications.request.params.get('q')).toBe('e-mail');
    expect(notifications.request.params.get('status')).toBe('FAILED');
    expect(notifications.request.params.get('channel')).toBe('EMAIL');
    notifications.flush({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 });
  });
});
