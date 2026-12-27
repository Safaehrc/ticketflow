import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AccountApiService } from './core/account-api.service';
import { AuthService } from './core/auth/auth.service';
import { of } from 'rxjs';

const authStub = {
  isAuthenticated: signal(false),
  isClient: signal(false),
  isOrganizer: signal(false),
  isAdmin: signal(false),
  username: signal<string | null>(null),
  error: signal<string | null>(null),
  initialize: async () => undefined,
  login: async () => undefined,
  logout: async () => undefined,
};

describe('App', () => {
  beforeEach(async () => {
    authStub.isAuthenticated.set(false);
    authStub.isClient.set(false);
    authStub.isOrganizer.set(false);
    authStub.isAdmin.set(false);
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authStub },
        { provide: AccountApiService, useValue: { myNotifications: () => of([]) } },
      ],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should render the TicketFlow brand', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.brand')?.textContent).toContain('ticketflow');
  });

  it('shows client navigation only to clients', async () => {
    authStub.isAuthenticated.set(true);
    authStub.isClient.set(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    fixture.detectChanges();

    const links = fixture.nativeElement as HTMLElement;
    expect(links.textContent).toContain('Mon espace');
    expect(links.textContent).toContain('Mes billets');
    expect(links.textContent).toContain('Mes réservations');
    expect(links.textContent).not.toContain('Administration');
    expect(links.textContent).not.toContain('Espace organisateur');
  });

  it('opens the notification panel from the bell button', async () => {
    authStub.isAuthenticated.set(true);
    authStub.isClient.set(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    fixture.detectChanges();

    const bell = fixture.nativeElement.querySelector('.notification-toggle') as HTMLButtonElement;
    bell.click();
    fixture.detectChanges();

    expect(bell.getAttribute('aria-expanded')).toBe('true');
    expect((fixture.nativeElement as HTMLElement).querySelector('#customer-notifications')?.textContent)
      .toContain('Vous n’avez aucune notification');
  });

  it('shows admin navigation only to administrators', async () => {
    authStub.isAuthenticated.set(true);
    authStub.isAdmin.set(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    fixture.detectChanges();

    const links = fixture.nativeElement as HTMLElement;
    expect(links.textContent).toContain('Administration');
    expect(links.textContent).toContain('Espace organisateur');
    expect(links.textContent).not.toContain('Mes réservations');
  });

  it('shows booking lookup to organizers but not admin controls', async () => {
    authStub.isAuthenticated.set(true);
    authStub.isOrganizer.set(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    fixture.detectChanges();

    const links = fixture.nativeElement as HTMLElement;
    expect(links.textContent).toContain('Espace organisateur');
    expect(links.textContent).not.toContain('Administration');
    expect(links.textContent).not.toContain('Mes réservations');
  });
});
