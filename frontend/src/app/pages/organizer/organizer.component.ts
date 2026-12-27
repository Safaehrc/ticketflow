import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, ElementRef, OnDestroy, OnInit, ViewChild, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { FormsModule } from '@angular/forms';
import type { IScannerControls } from '@zxing/browser';
import { AuthService } from '../../core/auth/auth.service';
import { AdminApiService } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';
import { BookingApiService } from '../../core/booking-api.service';
import { EventApiService } from '../../core/event-api.service';
import { TicketApiService } from '../../core/ticket-api.service';
import { Booking, CreateEventRequest, EventUpdateRequest, ManagedEvent, Ticket, TicketValidationResponse } from '../../core/models';

@Component({
  selector: 'app-organizer',
  imports: [CurrencyPipe, DatePipe, FormsModule, ReactiveFormsModule],
  templateUrl: './organizer.component.html',
  styleUrl: './organizer.component.scss',
})
export class OrganizerComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(BookingApiService);
  private readonly adminApi = inject(AdminApiService);
  private readonly eventApi = inject(EventApiService);
  private readonly ticketApi = inject(TicketApiService);
  private scannerControls: IScannerControls | null = null;
  @ViewChild('ticketScanner') private ticketScanner?: ElementRef<HTMLVideoElement>;

  readonly auth = inject(AuthService);
  readonly categories = signal<Array<{ id: number; name: string }>>([]);
  readonly venues = signal<Array<{ id: number; name: string; city: string; address: string; capacity: number }>>([]);
  readonly reference = signal('');
  readonly booking = signal<Booking | null>(null);
  readonly bookingTicket = signal<Ticket | null>(null);
  readonly ticketBookingReference = signal<string | null>(null);
  readonly ticketLoading = signal(false);
  readonly ticketError = signal<string | null>(null);
  readonly allBookings = signal<Booking[]>([]);
  readonly allBookingsPage = signal(0);
  readonly allBookingsTotal = signal(0);
  readonly allBookingsPageSize = 10;
  readonly allBookingsLoading = signal(false);
  readonly allBookingsError = signal<string | null>(null);
  readonly managedEvents = signal<ManagedEvent[]>([]);
  readonly managedEventsLoading = signal(true);
  readonly managedEventsError = signal<string | null>(null);
  readonly managedEventsSuccess = signal<string | null>(null);
  readonly editingEventId = signal<number | null>(null);
  readonly eventActionBusyId = signal<number | null>(null);
  readonly loading = signal(false);
  readonly searched = signal(false);
  readonly error = signal<string | null>(null);
  readonly actionBusy = signal(false);
  readonly eventError = signal<string | null>(null);
  readonly eventSuccess = signal<string | null>(null);
  readonly optionsError = signal<string | null>(null);
  readonly categoryAdding = signal(false);
  readonly venueAdding = signal(false);
  readonly categoryBusy = signal(false);
  readonly venueBusy = signal(false);
  readonly newCategoryName = signal('');
  readonly newVenueName = signal('');
  readonly newVenueCity = signal('');
  readonly newVenueAddress = signal('');
  readonly newVenueCapacity = signal(100);
  readonly eventSaving = signal(false);
  readonly ticketCode = signal('');
  readonly ticketScanning = signal(false);
  readonly ticketScanError = signal<string | null>(null);
  readonly ticketValidation = signal<TicketValidationResponse | null>(null);
  readonly ticketValidationError = signal<string | null>(null);
  readonly ticketValidationBusy = signal(false);

  readonly eventForm = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    summary: ['', [Validators.required, Validators.maxLength(500)]],
    description: ['', Validators.maxLength(4000)],
    startsAt: ['', Validators.required],
    endsAt: [''],
    organizer: ['', Validators.required],
    venueId: [0, [Validators.required, Validators.min(1)]],
    categoryId: [0, [Validators.required, Validators.min(1)]],
    ticketTiers: this.fb.array([this.createTierForm()]),
  });
  readonly eventEditForm = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    summary: ['', [Validators.required, Validators.maxLength(500)]],
    description: ['', Validators.maxLength(4000)],
    startsAt: ['', Validators.required],
    endsAt: [''],
    organizer: ['', Validators.required],
  });

  get ticketTiers(): FormArray {
    return this.eventForm.controls.ticketTiers;
  }

  ngOnInit(): void {
    this.loadEventOptions();
    this.loadManagedEvents();
    if (this.auth.isAdmin()) {
      this.loadAllBookings();
    }
  }

  ngOnDestroy(): void {
    this.stopTicketScanner();
  }

  scrollToSection(event: Event, sectionId: string): void {
    event.preventDefault();
    document.getElementById(sectionId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  startTicketScanner(): void {
    const video = this.ticketScanner?.nativeElement;
    if (!video || this.ticketScanning()) {
      return;
    }

    this.ticketScanError.set(null);
    this.ticketScanning.set(true);
    void import('@zxing/browser')
      .then(({ BrowserQRCodeReader }) => {
        if (!this.ticketScanning()) {
          return undefined;
        }
        return new BrowserQRCodeReader().decodeFromVideoDevice(undefined, video, (result, _error, controls) => {
          this.scannerControls = controls;
          if (result) {
            this.ticketCode.set(result.getText().trim());
            this.stopTicketScanner();
            this.validateTicket();
          }
        });
      })
      .then((controls) => {
        if (controls) {
          if (this.ticketScanning()) {
            this.scannerControls = controls;
          } else {
            controls.stop();
          }
        }
      })
      .catch((error: unknown) => {
        this.ticketScanning.set(false);
        this.ticketScanError.set(apiErrorMessage(
          error,
          'Impossible d’accéder à la caméra. Saisissez le code du billet.',
        ));
      });
  }

  stopTicketScanner(): void {
    this.scannerControls?.stop();
    this.scannerControls = null;
    this.ticketScanning.set(false);
  }

  validateTicket(code = this.ticketCode()): void {
    const normalizedCode = code.trim();
    if (!normalizedCode) {
      this.ticketValidationError.set('Scannez un QR code ou saisissez le code du billet.');
      return;
    }
    if (this.ticketValidationBusy()) {
      return;
    }

    this.ticketCode.set(normalizedCode);
    this.ticketValidation.set(null);
    this.ticketValidationError.set(null);
    this.ticketValidationBusy.set(true);
    this.ticketApi.validate(normalizedCode).subscribe({
      next: (result) => {
        this.ticketValidation.set(result);
        this.ticketValidationBusy.set(false);
        const status = result.result === 'VALIDATED'
          ? 'USED'
          : result.result === 'CANCELLED'
            ? 'CANCELLED'
            : result.result === 'ALREADY_USED'
              ? 'USED'
              : null;
        if (status) {
          this.bookingTicket.update((ticket) => ticket?.ticketCode === result.ticketCode
            ? { ...ticket, status }
            : ticket);
        }
      },
      error: (error: unknown) => {
        this.ticketValidationError.set(apiErrorMessage(error, 'La vérification du billet a échoué.'));
        this.ticketValidationBusy.set(false);
      },
    });
  }

  ticketValidationLabel(result: TicketValidationResponse['result']): string {
    return {
      VALIDATED: 'Billet accepté',
      ALREADY_USED: 'Billet déjà utilisé',
      CANCELLED: 'Billet annulé',
      BOOKING_NOT_CONFIRMED: 'Réservation non confirmée',
      INVALID: 'Billet invalide',
    }[result];
  }

  addTier(): void {
    this.ticketTiers.push(this.createTierForm());
  }

  removeTier(index: number): void {
    if (this.ticketTiers.length > 1) {
      this.ticketTiers.removeAt(index);
    }
  }

  createEvent(): void {
    this.eventForm.markAllAsTouched();
    this.eventError.set(null);
    this.eventSuccess.set(null);
    if (this.eventForm.invalid || this.eventSaving() || this.optionsError()) {
      return;
    }

    const value = this.eventForm.getRawValue();
    const startsAt = new Date(value.startsAt);
    const endsAt = value.endsAt ? new Date(value.endsAt) : null;
    if (Number.isNaN(startsAt.getTime()) || (endsAt && Number.isNaN(endsAt.getTime()))) {
      this.eventError.set('Vérifiez les dates saisies.');
      return;
    }
    if (endsAt && endsAt <= startsAt) {
      this.eventError.set('La date de fin doit être postérieure à la date de début.');
      return;
    }

    const request: CreateEventRequest = {
      title: value.title.trim(),
      summary: value.summary.trim(),
      description: value.description.trim(),
      startsAt: startsAt.toISOString(),
      endsAt: endsAt?.toISOString() ?? null,
      organizer: value.organizer.trim(),
      venueId: value.venueId,
      categoryId: value.categoryId,
      ticketTiers: value.ticketTiers.map((tier) => ({
        name: tier.name.trim(),
        price: tier.price,
        capacity: tier.capacity,
      })),
    };

    this.eventSaving.set(true);
    this.eventApi.create(request).subscribe({
      next: (event) => {
        this.eventSuccess.set(`« ${event.title} » est publié et visible dans le catalogue.`);
        this.resetEventForm();
        this.loadManagedEvents();
        this.eventSaving.set(false);
      },
      error: (error: unknown) => {
        this.eventError.set(apiErrorMessage(error, 'La création a échoué. Vérifiez les informations et réessayez.'));
        this.eventSaving.set(false);
      },
    });
  }

  addCategory(): void {
    const name = this.newCategoryName().trim();
    if (!name || this.categoryBusy()) {
      return;
    }
    this.categoryBusy.set(true);
    this.eventError.set(null);
    this.eventApi.createCategory(name).subscribe({
      next: (category) => {
        this.categories.update((items) => [...items, category].sort((a, b) => a.name.localeCompare(b.name)));
        this.eventForm.controls.categoryId.setValue(category.id);
        this.newCategoryName.set('');
        this.categoryAdding.set(false);
        this.categoryBusy.set(false);
        this.optionsError.set(null);
      },
      error: (error: unknown) => {
        this.eventError.set(apiErrorMessage(error, 'Impossible d’ajouter cette catégorie.'));
        this.categoryBusy.set(false);
      },
    });
  }

  addVenue(): void {
    const venue = {
      name: this.newVenueName().trim(),
      city: this.newVenueCity().trim(),
      address: this.newVenueAddress().trim(),
      capacity: Number(this.newVenueCapacity()),
    };
    if (!venue.name || !venue.city || !Number.isFinite(venue.capacity) || venue.capacity < 1 || this.venueBusy()) {
      return;
    }
    this.venueBusy.set(true);
    this.eventError.set(null);
    this.eventApi.createVenue(venue).subscribe({
      next: (created) => {
        this.venues.update((items) => [...items, created].sort((a, b) =>
          a.city.localeCompare(b.city) || a.name.localeCompare(b.name)));
        this.eventForm.controls.venueId.setValue(created.id);
        this.newVenueName.set('');
        this.newVenueCity.set('');
        this.newVenueAddress.set('');
        this.newVenueCapacity.set(100);
        this.venueAdding.set(false);
        this.venueBusy.set(false);
        this.optionsError.set(null);
      },
      error: (error: unknown) => {
        this.eventError.set(apiErrorMessage(error, 'Impossible d’ajouter ce lieu.'));
        this.venueBusy.set(false);
      },
    });
  }

  search(): void {
    const reference = this.reference().trim();
    this.error.set(null);
    this.booking.set(null);
    this.bookingTicket.set(null);
    this.ticketBookingReference.set(null);
    this.ticketError.set(null);
    this.searched.set(false);
    if (!reference) {
      this.error.set('Saisissez une référence de réservation.');
      return;
    }

    this.loading.set(true);
    this.api.byReference(reference).subscribe({
      next: (booking) => {
        this.booking.set(booking);
        this.loading.set(false);
        this.searched.set(true);
        if (this.auth.isAdmin()) {
          this.loadBookingTicket(booking.bookingReference);
        }
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Réservation introuvable ou inaccessible.'));
        this.loading.set(false);
        this.searched.set(true);
      },
    });
  }

  statusLabel(status: Booking['status']): string {
    switch (status) {
      case 'PENDING_PAYMENT':
        return 'En attente de paiement';
      case 'CONFIRMED':
        return 'Confirmée';
      case 'EXPIRED':
        return 'Expirée';
      case 'CANCELLED':
        return 'Annulée';
      case 'REFUND_PENDING':
        return 'Remboursement en cours';
      case 'REFUNDED':
        return 'Remboursée';
    }
  }

  confirm(booking: Booking): void {
    this.updateBooking(booking, () => this.api.confirm(booking.id), 'La réservation n’a pas pu être confirmée.');
  }

  cancel(booking: Booking): void {
    this.updateBooking(booking, () => this.api.cancel(booking.id), 'La réservation n’a pas pu être annulée.');
  }

  editEvent(event: ManagedEvent): void {
    this.editingEventId.set(event.id);
    this.eventEditForm.setValue({
      title: event.title,
      summary: event.summary,
      description: event.description ?? '',
      startsAt: this.toDateTimeInput(event.startsAt),
      endsAt: event.endsAt ? this.toDateTimeInput(event.endsAt) : '',
      organizer: event.organizer,
    });
    this.managedEventsError.set(null);
  }

  saveEvent(event: ManagedEvent): void {
    this.eventEditForm.markAllAsTouched();
    if (this.eventEditForm.invalid || this.eventActionBusyId() !== null) {
      return;
    }

    const value = this.eventEditForm.getRawValue();
    const startsAt = new Date(value.startsAt);
    const endsAt = value.endsAt ? new Date(value.endsAt) : null;
    if (Number.isNaN(startsAt.getTime()) || (endsAt && Number.isNaN(endsAt.getTime()))) {
      this.managedEventsError.set('Vérifiez les dates saisies.');
      return;
    }
    if (endsAt && endsAt <= startsAt) {
      this.managedEventsError.set('La date de fin doit être postérieure à la date de début.');
      return;
    }

    const request: EventUpdateRequest = {
      title: value.title.trim(),
      summary: value.summary.trim(),
      description: value.description.trim(),
      startsAt: startsAt.toISOString(),
      endsAt: endsAt?.toISOString() ?? null,
      organizer: value.organizer.trim(),
    };
    this.runEventAction(
      event,
      () => this.eventApi.update(event.id, request),
      'L’événement a été modifié.',
    );
  }

  publishManagedEvent(event: ManagedEvent): void {
    this.runEventAction(event, () => this.eventApi.publish(event.id), 'L’événement est publié.');
  }

  unpublishManagedEvent(event: ManagedEvent): void {
    if (!window.confirm('Dépublier cet événement ? Les réservations existantes seront conservées.')) {
      return;
    }
    this.runEventAction(event, () => this.eventApi.unpublish(event.id), 'L’événement a été dépublié.');
  }

  cancelManagedEvent(event: ManagedEvent): void {
    if (!window.confirm(
      'Annuler cet événement et toutes ses réservations ? Les billets associés seront invalidés. Les remboursements sont simulés : aucun versement bancaire réel ne sera effectué.',
    )) {
      return;
    }
    this.runEventAction(
      event,
      () => this.eventApi.cancel(event.id),
      'Annulation enregistrée. Les billets associés sont invalidés et les remboursements restent en mode simulation.',
    );
  }

  cancelEventEdit(): void {
    this.editingEventId.set(null);
    this.eventEditForm.reset({
      title: '',
      summary: '',
      description: '',
      startsAt: '',
      endsAt: '',
      organizer: '',
    });
  }

  eventStatusLabel(status: ManagedEvent['status']): string {
    return {
      DRAFT: 'Dépublié',
      PUBLISHED: 'Publié',
      CLOSED: 'Clôturé',
      CANCELLED: 'Annulé',
      ARCHIVED: 'Archivé',
    }[status];
  }

  private updateBooking(
    booking: Booking,
    action: () => ReturnType<BookingApiService['confirm']>,
    fallback: string,
  ): void {
    if (!this.auth.isAdmin() || this.actionBusy()) {
      return;
    }
    this.error.set(null);
    this.actionBusy.set(true);
    action().subscribe({
      next: (updated) => {
        this.booking.set(updated);
        this.actionBusy.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, fallback));
        this.actionBusy.set(false);
      },
    });
  }

  private createTierForm() {
    return this.fb.group({
      name: ['STANDARD', Validators.required],
      price: [50, [Validators.required, Validators.min(0.01)]],
      capacity: [100, [Validators.required, Validators.min(1)]],
    });
  }

  private loadBookingTicket(reference: string): void {
    this.ticketBookingReference.set(reference);
    this.ticketLoading.set(true);
    this.adminApi.ticketByBookingReference(reference).subscribe({
      next: (ticket) => {
        if (this.ticketBookingReference() === reference) {
          this.bookingTicket.set(ticket);
          this.ticketLoading.set(false);
        }
      },
      error: (error: unknown) => {
        if (this.ticketBookingReference() === reference) {
          this.ticketError.set(apiErrorMessage(error, 'Aucun billet associé à cette réservation.'));
          this.ticketLoading.set(false);
        }
      },
    });
  }

  private loadEventOptions(): void {
    this.eventApi.creationOptions().subscribe({
      next: (options) => {
        this.categories.set(options.categories);
        this.venues.set(options.venues);
        this.optionsError.set(
          options.categories.length && options.venues.length
            ? null
            : 'Aucune catégorie ou salle disponible. Vérifiez les données de référence du service événements.',
        );
      },
      error: (error: unknown) => {
        this.optionsError.set(apiErrorMessage(error, 'Impossible de charger les catégories et les salles.'));
      },
    });
  }

  private loadAllBookings(): void {
    this.allBookingsLoading.set(true);
    this.adminApi.bookings({
      page: this.allBookingsPage(),
      size: this.allBookingsPageSize,
    }).subscribe({
      next: (result) => {
        this.allBookings.set(result.content);
        this.allBookingsTotal.set(result.totalElements);
        this.allBookingsLoading.set(false);
      },
      error: (error: unknown) => {
        this.allBookingsError.set(apiErrorMessage(error, 'Impossible de charger toutes les réservations.'));
        this.allBookingsLoading.set(false);
      },
    });
  }

  changeAllBookingsPage(delta: number): void {
    const lastPage = Math.max(0, Math.ceil(this.allBookingsTotal() / this.allBookingsPageSize) - 1);
    const nextPage = Math.max(0, Math.min(lastPage, this.allBookingsPage() + delta));
    if (nextPage !== this.allBookingsPage()) {
      this.allBookingsPage.set(nextPage);
      this.loadAllBookings();
    }
  }

  allBookingsPageCount(): number {
    return Math.ceil(this.allBookingsTotal() / this.allBookingsPageSize);
  }

  private loadManagedEvents(): void {
    this.managedEventsLoading.set(true);
    this.eventApi.managed().subscribe({
      next: (events) => {
        this.managedEvents.set(events);
        this.managedEventsLoading.set(false);
      },
      error: (error: unknown) => {
        this.managedEventsError.set(apiErrorMessage(error, 'Impossible de charger vos événements.'));
        this.managedEventsLoading.set(false);
      },
    });
  }

  private runEventAction(
    event: ManagedEvent,
    action: () => ReturnType<EventApiService['publish']>,
    successMessage: string,
  ): void {
    if (this.eventActionBusyId() !== null) {
      return;
    }
    this.managedEventsError.set(null);
    this.managedEventsSuccess.set(null);
    this.eventActionBusyId.set(event.id);
    action().subscribe({
      next: (updated) => {
        this.managedEvents.update((events) => events.map((item) => item.id === event.id ? updated : item));
        this.editingEventId.set(null);
        this.eventActionBusyId.set(null);
        this.managedEventsSuccess.set(successMessage);
      },
      error: (error: unknown) => {
        this.managedEventsError.set(apiErrorMessage(error, 'Impossible de mettre à jour cet événement.'));
        this.eventActionBusyId.set(null);
      },
    });
  }

  private toDateTimeInput(value: string): string {
    return new Date(value).toISOString().slice(0, 16);
  }

  private resetEventForm(): void {
    this.eventForm.reset({
      title: '',
      summary: '',
      description: '',
      startsAt: '',
      endsAt: '',
      organizer: '',
      venueId: 0,
      categoryId: 0,
    });
    this.ticketTiers.clear();
    this.ticketTiers.push(this.createTierForm());
  }
}
