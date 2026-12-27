import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { apiErrorMessage } from '../../core/api-error';
import { BookingApiService } from '../../core/booking-api.service';
import { EventApiService } from '../../core/event-api.service';
import { Booking, EventDetail as EventDetails, TicketTier } from '../../core/models';

@Component({
  selector: 'app-event-detail',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './event-detail.component.html',
  styleUrl: './event-detail.component.scss',
})
export class EventDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly eventsApi = inject(EventApiService);
  private readonly bookingsApi = inject(BookingApiService);

  protected readonly auth = inject(AuthService);
  readonly event = signal<EventDetails | null>(null);
  readonly selectedTierId = signal<number | null>(null);
  readonly quantity = signal(1);
  readonly loading = signal(true);
  readonly submitting = signal(false);
  readonly error = signal<string | null>(null);
  readonly bookingCreated = signal<Booking | null>(null);

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isSafeInteger(id) || id < 1) {
      this.error.set('Cet événement est introuvable.');
      this.loading.set(false);
      return;
    }

    this.eventsApi.get(id).subscribe({
      next: (event) => {
        this.event.set(event);
        this.selectedTierId.set(event.ticketTiers.find((tier) => tier.availableCapacity > 0)?.id ?? null);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger cet événement.'));
        this.loading.set(false);
      },
    });
  }

  selectedTier(): TicketTier | null {
    return this.event()?.ticketTiers.find((tier) => tier.id === this.selectedTierId()) ?? null;
  }

  setQuantity(value: string): void {
    const quantity = Number(value);
    if (Number.isInteger(quantity) && quantity >= 1 && quantity <= 10) {
      this.quantity.set(quantity);
    }
  }

  setQuantityFromEvent(event: Event): void {
    if (event.target instanceof HTMLSelectElement) {
      this.setQuantity(event.target.value);
    }
  }

  selectTier(tier: TicketTier): void {
    this.selectedTierId.set(tier.id);
    if (tier.availableCapacity > 0) {
      this.quantity.set(Math.min(this.quantity(), tier.availableCapacity));
    }
  }

  maxAvailable(): number {
    return Math.min(this.selectedTier()?.availableCapacity ?? 10, 10);
  }

  async reserve(): Promise<void> {
    if (!this.auth.isAuthenticated()) {
      await this.auth.login();
      return;
    }
    const event = this.event();
    if (!event || this.submitting()) {
      return;
    }

    this.submitting.set(true);
    this.error.set(null);
    this.bookingsApi
      .create({
        eventId: event.id,
        quantity: this.quantity(),
        ticketTierId: this.selectedTierId(),
        idempotencyKey: crypto.randomUUID(),
      })
      .subscribe({
        next: (booking) => {
          this.bookingCreated.set(booking);
          this.submitting.set(false);
        },
        error: (error: unknown) => {
          this.error.set(apiErrorMessage(error, 'La réservation a échoué. Vérifiez les places disponibles.'));
          this.submitting.set(false);
        },
      });
  }

  protected async login(): Promise<void> {
    try {
      await this.auth.login();
    } catch (error) {
      this.error.set(error instanceof Error ? error.message : 'La connexion est indisponible.');
    }
  }
}
