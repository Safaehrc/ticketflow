import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { EventApiService } from './event-api.service';

describe('EventApiService', () => {
  let api: EventApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(EventApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends event filters and paging to the gateway', () => {
    api.search({ q: 'jazz', city: 'Rabat', category: 'Concert', page: 1, size: 12 }).subscribe();

    const request = http.expectOne((req) => req.url === '/api/v1/events');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('q')).toBe('jazz');
    expect(request.request.params.get('city')).toBe('Rabat');
    expect(request.request.params.get('category')).toBe('Concert');
    expect(request.request.params.get('page')).toBe('1');
    expect(request.request.params.get('size')).toBe('12');
    request.flush({ content: [], page: 1, size: 12, totalElements: 0, totalPages: 0 });
  });

  it('loads one event by its identifier', () => {
    api.get(42).subscribe();

    const request = http.expectOne('/api/v1/events/42');
    expect(request.request.method).toBe('GET');
    request.flush({ id: 42 });
  });

  it('loads the venue and category options for event organizers', () => {
    api.creationOptions().subscribe();

    const request = http.expectOne('/api/v1/events/creation-options');
    expect(request.request.method).toBe('GET');
    request.flush({ categories: [], venues: [] });
  });

  it('publishes a new event with its ticket tiers', () => {
    const eventRequest = {
      title: 'Festival',
      summary: 'Une belle soirée',
      description: '',
      startsAt: '2027-06-01T18:00:00.000Z',
      endsAt: null,
      organizer: 'TicketFlow',
      venueId: 2,
      categoryId: 1,
      ticketTiers: [{ name: 'STANDARD', price: 50, capacity: 100 }],
    };

    api.create(eventRequest).subscribe();

    const request = http.expectOne('/api/v1/events');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(eventRequest);
    request.flush({ id: 12, title: 'Festival' });
  });

  it('manages owned events and sends lifecycle actions to the event API', () => {
    api.managed().subscribe();
    const list = http.expectOne('/api/v1/events/manage');
    expect(list.request.method).toBe('GET');
    list.flush([]);

    const update = {
      title: 'Festival mis à jour',
      summary: 'Résumé',
      description: '',
      startsAt: '2027-06-02T18:00:00.000Z',
      endsAt: null,
      organizer: 'TicketFlow',
    };
    api.update(12, update).subscribe();
    const save = http.expectOne('/api/v1/events/12');
    expect(save.request.method).toBe('PUT');
    expect(save.request.body).toEqual(update);
    save.flush({ id: 12, ...update, city: 'Rabat', status: 'PUBLISHED' });

    api.unpublish(12).subscribe();
    const unpublish = http.expectOne('/api/v1/events/12/unpublish');
    expect(unpublish.request.method).toBe('POST');
    unpublish.flush({ id: 12, status: 'DRAFT' });

    api.publish(12).subscribe();
    const publish = http.expectOne('/api/v1/events/12/publish');
    expect(publish.request.method).toBe('POST');
    publish.flush({ id: 12, status: 'PUBLISHED' });

    api.cancel(12).subscribe();
    const cancel = http.expectOne('/api/v1/events/12/cancel');
    expect(cancel.request.method).toBe('POST');
    cancel.flush({ id: 12, status: 'CANCELLED' });
  });
});
