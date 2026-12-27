import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AccountApiService } from './account-api.service';

describe('AccountApiService', () => {
  let api: AccountApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AccountApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('uses the self-service routes for customer profile, tickets, notifications, and Telegram', () => {
    api.profile().subscribe();
    const profile = http.expectOne('/api/customers/me');
    expect(profile.request.method).toBe('GET');
    profile.flush({ id: 1 });

    api.updateProfile({ firstName: 'Ada', lastName: 'Lovelace', email: 'ada@example.com', phone: null }).subscribe();
    const update = http.expectOne('/api/customers/me');
    expect(update.request.method).toBe('PUT');
    update.flush({ id: 1 });

    api.myTickets().subscribe();
    const tickets = http.expectOne('/api/v1/tickets/me');
    expect(tickets.request.method).toBe('GET');
    tickets.flush([]);

    api.reconcileMyTickets().subscribe();
    const reconciledTickets = http.expectOne('/api/v1/tickets/me/reconcile');
    expect(reconciledTickets.request.method).toBe('POST');
    reconciledTickets.flush([]);

    api.myNotifications().subscribe();
    const notifications = http.expectOne('/api/notifications/me');
    expect(notifications.request.method).toBe('GET');
    notifications.flush([]);

    api.createTelegramLink().subscribe();
    const createLink = http.expectOne('/api/v1/assistant/telegram/link');
    expect(createLink.request.method).toBe('POST');
    createLink.flush({ code: 'ABC123', expiresAt: '2027-01-01T00:00:00Z', instructions: 'Link' });

    api.unlinkTelegram().subscribe();
    const unlink = http.expectOne('/api/v1/assistant/telegram/link');
    expect(unlink.request.method).toBe('DELETE');
    unlink.flush(null);
  });
});
