import { CurrencyPipe, DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { apiErrorMessage, isNotFoundError } from '../../core/api-error';
import { AccountApiService } from '../../core/account-api.service';
import { BookingApiService } from '../../core/booking-api.service';
import { PaymentApiService } from '../../core/payment-api.service';
import { Booking, EventDetail, Ticket } from '../../core/models';
import { TicketQrComponent } from '../../shared/ticket-qr.component';
import { EventApiService } from '../../core/event-api.service';
import { TicketPdfService } from '../../core/ticket-pdf.service';

@Component({
  selector: 'app-my-bookings',
  imports: [CurrencyPipe, DatePipe, NgTemplateOutlet, RouterLink, TicketQrComponent],
  templateUrl: './my-bookings.component.html',
  styleUrl: './my-bookings.component.scss',
})
export class MyBookingsComponent implements OnInit {
  private readonly api = inject(BookingApiService);
  private readonly payments = inject(PaymentApiService);
  private readonly accountApi = inject(AccountApiService);
  private readonly eventApi = inject(EventApiService);
  private readonly ticketPdf = inject(TicketPdfService);

  readonly bookings = signal<Booking[]>([]);
  readonly confirmedCount = computed(() => this.bookings().filter((booking) => booking.status === 'CONFIRMED').length);
  readonly pendingCount = computed(() => this.bookings().filter((booking) => booking.status === 'PENDING_PAYMENT').length);
  readonly historyCount = computed(() =>
    this.bookings().filter((booking) =>
      ['EXPIRED', 'CANCELLED', 'REFUND_PENDING', 'REFUNDED'].includes(booking.status),
    ).length,
  );
  readonly tickets = signal<Ticket[]>([]);
  readonly events = signal<Record<number, EventDetail>>({});
  readonly ticketsLoading = signal(true);
  readonly ticketsError = signal<string | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly success = signal<string | null>(null);
  readonly busyId = signal<number | null>(null);
  readonly exportingReference = signal<string | null>(null);
  readonly exportError = signal<string | null>(null);

  ngOnInit(): void {
    this.loadBookings();
    this.loadTickets();
  }

  ticketsForBooking(booking: Booking): Ticket[] {
    return this.tickets()
      .filter((ticket) => ticket.bookingReference === booking.bookingReference)
      .sort((a, b) => a.ticketNumber - b.ticketNumber);
  }

  eventForBooking(booking: Booking): EventDetail | undefined {
    return this.events()[booking.eventId];
  }

  allTicketsCancelled(booking: Booking): boolean {
    const tickets = this.ticketsForBooking(booking);
    return tickets.length > 0 && tickets.every((ticket) => ticket.status === 'CANCELLED');
  }

  validTicketCount(booking: Booking): number {
    return this.ticketsForBooking(booking).filter((ticket) => ticket.status === 'VALID').length;
  }

  async exportBookingTickets(booking: Booking): Promise<void> {
    const tickets = this.ticketsForBooking(booking).filter((ticket) => ticket.status === 'VALID');
    if (tickets.length === 0 || this.exportingReference()) {
      return;
    }

    this.exportingReference.set(booking.bookingReference);
    this.exportError.set(null);
    try {
      await this.ticketPdf.download(booking, this.eventForBooking(booking), tickets);
    } catch (error) {
      this.exportError.set(apiErrorMessage(error, 'Impossible de générer le PDF des billets.'));
    } finally {
      this.exportingReference.set(null);
    }
  }

  ticketStatusLabel(status: Ticket['status']): string {
    return { VALID: 'Valide', USED: 'Utilisé', CANCELLED: 'Annulé' }[status];
  }

  confirm(booking: Booking): void {
    if (this.busyId() !== null) {
      return;
    }
    this.busyId.set(booking.id);
    this.error.set(null);
    this.success.set(null);
    this.payments
      .simulate(booking.bookingReference)
      .pipe(switchMap((payment) => {
        if (payment.status !== 'SIMULATED' || payment.mode !== 'DEMO') {
          throw new Error('La simulation de paiement n’a pas abouti.');
        }
        return this.api.confirm(booking.id);
      }))
      .subscribe({
        next: (updated) => {
          this.bookings.update((bookings) => bookings.map((item) => (item.id === updated.id ? updated : item)));
          this.busyId.set(null);
          this.success.set(`Paiement de démonstration accepté pour ${booking.bookingReference}. Aucun débit réel n’a été effectué.`);
          this.refreshTicketAfterConfirmation(updated.bookingReference);
        },
        error: (error: unknown) => {
          this.error.set(apiErrorMessage(error, 'Le paiement ou la confirmation de la réservation a échoué.'));
          this.busyId.set(null);
        },
      });
  }

  cancel(booking: Booking): void {
    this.runAction(booking, () => this.api.cancel(booking.id), 'La réservation n’a pas pu être annulée.');
  }

  statusLabel(status: Booking['status']): string {
    switch (status) {
      case 'PENDING_PAYMENT':
        return 'En attente';
      case 'CONFIRMED':
        return 'Confirmée';
      case 'EXPIRED':
        return 'Expirée';
      case 'CANCELLED':
        return 'Annulée';
      case 'REFUND_PENDING':
        return 'Remboursement en cours';
      case 'REFUNDED':
        return 'Remboursement simulé';
    }
  }

  private loadBookings(): void {
    this.loading.set(true);
    this.error.set(null);
    this.success.set(null);
    this.api.mine().subscribe({
      next: (bookings) => {
        this.bookings.set(bookings);
        this.loading.set(false);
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
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger vos réservations.'));
        this.loading.set(false);
      },
    });
  }

  private refreshTicketAfterConfirmation(bookingReference: string, attempt = 0): void {
    this.ticketsLoading.set(true);
    this.ticketsError.set(null);
    this.accountApi.reconcileMyTickets().subscribe({
      next: (tickets) => {
        this.tickets.set(tickets);
        if (tickets.some((ticket) => ticket.bookingReference === bookingReference) || attempt >= 10) {
          this.ticketsLoading.set(false);
          return;
        }
        window.setTimeout(() => this.refreshTicketAfterConfirmation(bookingReference, attempt + 1), 500);
      },
      error: (error: unknown) => {
        this.ticketsError.set(apiErrorMessage(error, 'Impossible de charger les billets associés.'));
        this.ticketsLoading.set(false);
      },
    });
  }

  private loadTickets(): void {
    this.accountApi.reconcileMyTickets().subscribe({
      next: (tickets) => {
        this.tickets.set(tickets);
        this.ticketsLoading.set(false);
      },
      error: (error: unknown) => {
        this.ticketsError.set(apiErrorMessage(error, 'Impossible de charger les billets associés.'));
        this.ticketsLoading.set(false);
      },
    });
  }

  private runAction(booking: Booking, action: () => ReturnType<BookingApiService['confirm']>, fallback: string): void {
    if (this.busyId() !== null) {
      return;
    }
    this.busyId.set(booking.id);
    this.error.set(null);
    this.success.set(null);
    action().subscribe({
      next: (updated) => {
        this.bookings.update((bookings) => bookings.map((item) => (item.id === updated.id ? updated : item)));
        this.busyId.set(null);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, fallback));
        this.busyId.set(null);
      },
    });
  }
}
