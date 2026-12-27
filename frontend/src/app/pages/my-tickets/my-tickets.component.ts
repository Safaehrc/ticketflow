import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { apiErrorMessage, isNotFoundError } from '../../core/api-error';
import { AccountApiService } from '../../core/account-api.service';
import { Booking, EventDetail, Ticket } from '../../core/models';
import { BookingApiService } from '../../core/booking-api.service';
import { EventApiService } from '../../core/event-api.service';
import { TicketQrComponent } from '../../shared/ticket-qr.component';

@Component({
  selector: 'app-my-tickets',
  imports: [CurrencyPipe, DatePipe, RouterLink, TicketQrComponent],
  templateUrl: './my-tickets.component.html',
  styleUrl: './my-tickets.component.scss',
})
export class MyTicketsComponent implements OnInit {
  private readonly api = inject(AccountApiService);
  private readonly bookingApi = inject(BookingApiService);
  private readonly eventApi = inject(EventApiService);

  readonly tickets = signal<Ticket[]>([]);
  readonly bookings = signal<Booking[]>([]);
  readonly events = signal<Record<number, EventDetail>>({});
  readonly activeTickets = computed(() => this.tickets().filter((ticket) => ticket.status === 'VALID'));
  readonly ticketHistory = computed(() => this.tickets().filter((ticket) => ticket.status !== 'VALID'));
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.bookingApi.mine().subscribe({
      next: (bookings) => {
        this.bookings.set(bookings);
        const eventIds = [...new Set(bookings.map((booking) => booking.eventId))];
        for (const eventId of eventIds) {
          this.eventApi.get(eventId).subscribe({
            next: (event) => this.events.update((events) => ({ ...events, [eventId]: event })),
            error: (error: unknown) => {
              if (!isNotFoundError(error)) {
                this.error.set(apiErrorMessage(error, 'Certaines informations d’événement sont indisponibles.'));
              }
            },
          });
        }
      },
      error: (error: unknown) => this.error.set(apiErrorMessage(error, 'Impossible de charger les détails des événements.')),
    });
    this.api.reconcileMyTickets().subscribe({
      next: (tickets) => {
        this.tickets.set([...tickets].sort((a, b) =>
          a.bookingReference === b.bookingReference
            ? a.ticketNumber - b.ticketNumber
            : b.issuedAt.localeCompare(a.issuedAt)));
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger vos billets.'));
        this.loading.set(false);
      },
    });
  }

  bookingForTicket(ticket: Ticket): Booking | undefined {
    return this.bookings().find((booking) => booking.bookingReference === ticket.bookingReference);
  }

  eventForTicket(ticket: Ticket): EventDetail | undefined {
    const booking = this.bookingForTicket(ticket);
    return booking ? this.events()[booking.eventId] : undefined;
  }
}
