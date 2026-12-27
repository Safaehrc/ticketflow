import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminApiService } from '../../core/admin-api.service';
import { apiErrorMessage } from '../../core/api-error';
import { EventApiService } from '../../core/event-api.service';
import {
  AdminConfigMessage,
  Booking,
  BookingStatus,
  CustomerProfile,
  EventSummary,
  Notification,
  PageResponse,
  Ticket,
} from '../../core/models';

@Component({
  selector: 'app-admin',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, RouterLink],
  templateUrl: './admin.component.html',
  styleUrl: './admin.component.scss',
})
export class AdminComponent implements OnInit {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(EventApiService);
  private readonly adminApi = inject(AdminApiService);

  readonly events = signal<EventSummary[]>([]);
  readonly customers = signal<CustomerProfile[]>([]);
  readonly customerSearch = signal('');
  readonly customerPage = signal(0);
  readonly customerTotal = signal(0);
  readonly bookings = signal<Booking[]>([]);
  readonly bookingSearch = signal('');
  readonly bookingStatus = signal<BookingStatus | ''>('');
  readonly bookingPage = signal(0);
  readonly bookingTotal = signal(0);
  readonly tickets = signal<Ticket[]>([]);
  readonly ticketSearch = signal('');
  readonly ticketStatus = signal<Ticket['status'] | ''>('');
  readonly ticketPage = signal(0);
  readonly ticketTotal = signal(0);
  readonly notifications = signal<Notification[]>([]);
  readonly notificationSearch = signal('');
  readonly notificationStatus = signal<Notification['status'] | ''>('');
  readonly notificationChannel = signal<Notification['channel'] | ''>('');
  readonly notificationPage = signal(0);
  readonly notificationTotal = signal(0);
  readonly listPageSize = 10;
  readonly configMessage = signal<AdminConfigMessage | null>(null);
  readonly section = signal<'events' | 'customers' | 'bookings' | 'tickets' | 'notifications' | 'config'>('events');
  readonly filteredBookings = computed(() => {
    return this.bookings();
  });
  readonly loading = signal(true);
  readonly dataLoading = signal(false);
  readonly saving = signal(false);
  readonly error = signal<string | null>(null);
  readonly success = signal<string | null>(null);
  readonly editingCustomerId = signal<number | null>(null);
  readonly creatingCustomer = signal(false);
  readonly customerDetailsId = signal<number | null>(null);
  readonly customerDetails = signal<CustomerProfile | null>(null);
  readonly customerDetailsLoading = signal(false);
  readonly customerDetailsError = signal<string | null>(null);
  readonly notificationDetailsId = signal<number | null>(null);
  readonly notificationDetails = signal<Notification | null>(null);
  readonly notificationDetailsLoading = signal(false);
  readonly notificationDetailsError = signal<string | null>(null);

  readonly customerForm = this.fb.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
  });
  readonly configForm = this.fb.group({
    message: ['', [Validators.required, Validators.maxLength(120)]],
  });
  ngOnInit(): void {
    this.loadEvents();
  }

  selectSection(section: 'events' | 'customers' | 'bookings' | 'tickets' | 'notifications' | 'config'): void {
    this.section.set(section);
    this.error.set(null);
    this.success.set(null);
    if (section === 'customers') {
      this.loadCustomers();
    } else if (section === 'bookings') {
      this.loadBookings();
    } else if (section === 'tickets') {
      this.loadTickets();
    } else if (section === 'notifications') {
      this.loadNotifications();
    } else if (section === 'config') {
      this.loadConfigMessage();
    }
  }

  bookingStatusLabel(status: BookingStatus): string {
    return {
      PENDING_PAYMENT: 'En attente de paiement',
      CONFIRMED: 'Confirmée',
      EXPIRED: 'Expirée',
      CANCELLED: 'Annulée',
      REFUND_PENDING: 'Remboursement en cours',
      REFUNDED: 'Remboursée',
    }[status];
  }

  updateBookingSearch(event: Event): void {
    if (event.target instanceof HTMLInputElement) {
      this.bookingSearch.set(event.target.value);
    }
  }

  updateSearch(event: Event, target: 'customers' | 'tickets' | 'notifications'): void {
    if (!(event.target instanceof HTMLInputElement)) {
      return;
    }
    if (target === 'customers') {
      this.customerSearch.set(event.target.value);
    } else if (target === 'tickets') {
      this.ticketSearch.set(event.target.value);
    } else {
      this.notificationSearch.set(event.target.value);
    }
  }

  updateStatus(event: Event, target: 'bookings' | 'tickets' | 'notifications'): void {
    if (!(event.target instanceof HTMLSelectElement)) {
      return;
    }
    const value = event.target.value;
    if (target === 'bookings') {
      this.bookingStatus.set(value as BookingStatus | '');
      this.bookingPage.set(0);
      this.loadBookings();
    } else if (target === 'tickets') {
      this.ticketStatus.set(value as Ticket['status'] | '');
      this.ticketPage.set(0);
      this.loadTickets();
    } else {
      this.notificationStatus.set(value as Notification['status'] | '');
      this.notificationPage.set(0);
      this.loadNotifications();
    }
  }

  updateNotificationChannel(event: Event): void {
    if (event.target instanceof HTMLSelectElement) {
      this.notificationChannel.set(event.target.value as Notification['channel'] | '');
      this.notificationPage.set(0);
      this.loadNotifications();
    }
  }

  searchList(target: 'customers' | 'bookings' | 'tickets' | 'notifications'): void {
    if (target === 'customers') {
      this.customerPage.set(0);
      this.loadCustomers();
    } else if (target === 'bookings') {
      this.bookingPage.set(0);
      this.loadBookings();
    } else if (target === 'tickets') {
      this.ticketPage.set(0);
      this.loadTickets();
    } else {
      this.notificationPage.set(0);
      this.loadNotifications();
    }
  }

  changePage(target: 'customers' | 'bookings' | 'tickets' | 'notifications', delta: number): void {
    const pageSignal = target === 'customers' ? this.customerPage
      : target === 'bookings' ? this.bookingPage
        : target === 'tickets' ? this.ticketPage
          : this.notificationPage;
    const total = target === 'customers' ? this.customerTotal()
      : target === 'bookings' ? this.bookingTotal()
        : target === 'tickets' ? this.ticketTotal()
          : this.notificationTotal();
    const lastPage = Math.max(0, Math.ceil(total / this.listPageSize) - 1);
    const nextPage = Math.max(0, Math.min(lastPage, pageSignal() + delta));
    if (nextPage === pageSignal()) {
      return;
    }
    pageSignal.set(nextPage);
    if (target === 'customers') {
      this.loadCustomers();
    } else if (target === 'bookings') {
      this.loadBookings();
    } else if (target === 'tickets') {
      this.loadTickets();
    } else {
      this.loadNotifications();
    }
  }

  pageLabel(page: number, total: number): string {
    const pages = Math.ceil(total / this.listPageSize);
    return `${pages ? page + 1 : 0} / ${pages}`;
  }

  toggleCustomerDetails(customer: CustomerProfile): void {
    if (this.customerDetailsId() === customer.id) {
      this.customerDetailsId.set(null);
      this.customerDetails.set(null);
      this.customerDetailsError.set(null);
      return;
    }

    this.customerDetailsId.set(customer.id);
    this.customerDetails.set(null);
    this.customerDetailsError.set(null);
    this.customerDetailsLoading.set(true);
    this.adminApi.customer(customer.id).subscribe({
      next: (details) => {
        if (this.customerDetailsId() === customer.id) {
          this.customerDetails.set(details);
          this.customerDetailsLoading.set(false);
        }
      },
      error: (error: unknown) => {
        if (this.customerDetailsId() === customer.id) {
          this.customerDetailsError.set(apiErrorMessage(error, 'Impossible de charger la fiche client.'));
          this.customerDetailsLoading.set(false);
        }
      },
    });
  }

  toggleNotificationDetails(notification: Notification): void {
    if (this.notificationDetailsId() === notification.id) {
      this.notificationDetailsId.set(null);
      this.notificationDetails.set(null);
      this.notificationDetailsError.set(null);
      return;
    }

    this.notificationDetailsId.set(notification.id);
    this.notificationDetails.set(null);
    this.notificationDetailsError.set(null);
    this.notificationDetailsLoading.set(true);
    this.adminApi.notification(notification.id).subscribe({
      next: (details) => {
        if (this.notificationDetailsId() === notification.id) {
          this.notificationDetails.set(details);
          this.notificationDetailsLoading.set(false);
        }
      },
      error: (error: unknown) => {
        if (this.notificationDetailsId() === notification.id) {
          this.notificationDetailsError.set(
            apiErrorMessage(error, 'Impossible de charger le détail de la notification.'),
          );
          this.notificationDetailsLoading.set(false);
        }
      },
    });
  }

  editCustomer(customer: CustomerProfile): void {
    this.creatingCustomer.set(false);
    this.editingCustomerId.set(customer.id);
    this.customerForm.setValue({
      firstName: customer.firstName,
      lastName: customer.lastName,
      email: customer.email,
      phone: customer.phone ?? '',
    });
  }

  saveCustomer(): void {
    const id = this.editingCustomerId();
    this.customerForm.markAllAsTouched();
    if (id === null || this.customerForm.invalid || this.saving()) {
      return;
    }
    const value = this.customerForm.getRawValue();
    this.saving.set(true);
    this.adminApi
      .updateCustomer(id, {
        firstName: value.firstName.trim(),
        lastName: value.lastName.trim(),
        email: value.email.trim(),
        phone: value.phone.trim() || null,
      })
      .subscribe({
        next: (customer) => {
          this.customers.update((customers) => customers.map((item) => (item.id === id ? customer : item)));
          if (this.customerDetailsId() === id) {
            this.customerDetails.set(customer);
          }
          this.editingCustomerId.set(null);
          this.saving.set(false);
          this.success.set('Le profil client a été mis à jour.');
        },
        error: (error: unknown) => {
          this.error.set(apiErrorMessage(error, 'Impossible de modifier ce client.'));
          this.saving.set(false);
        },
      });
  }

  startCreateCustomer(): void {
    this.editingCustomerId.set(null);
    this.customerForm.reset({ firstName: '', lastName: '', email: '', phone: '' });
    this.creatingCustomer.set(true);
    this.error.set(null);
    this.success.set(null);
  }

  createCustomer(): void {
    this.customerForm.markAllAsTouched();
    if (this.customerForm.invalid || this.saving()) {
      return;
    }
    const value = this.customerForm.getRawValue();
    this.saving.set(true);
    this.adminApi
      .createCustomer({
        firstName: value.firstName.trim(),
        lastName: value.lastName.trim(),
        email: value.email.trim(),
        phone: value.phone.trim() || null,
      })
      .subscribe({
        next: (customer) => {
          this.customerPage.set(0);
          this.loadCustomers();
          this.creatingCustomer.set(false);
          this.customerForm.reset({ firstName: '', lastName: '', email: '', phone: '' });
          this.saving.set(false);
          this.success.set('Le profil client a été créé.');
        },
        error: (error: unknown) => {
          this.error.set(apiErrorMessage(error, 'Impossible de créer ce profil client.'));
          this.saving.set(false);
        },
      });
  }

  deleteCustomer(customer: CustomerProfile): void {
    if (!window.confirm(`Supprimer le profil de ${customer.firstName} ${customer.lastName} ?`)) {
      return;
    }
    this.error.set(null);
    this.adminApi.deleteCustomer(customer.id).subscribe({
      next: () => {
        this.customers.update((customers) => customers.filter((item) => item.id !== customer.id));
        this.customerTotal.update((total) => Math.max(0, total - 1));
        if (this.customers().length === 0 && this.customerPage() > 0) {
          this.customerPage.update((page) => page - 1);
        }
        this.loadCustomers();
        if (this.customerDetailsId() === customer.id) {
          this.customerDetailsId.set(null);
          this.customerDetails.set(null);
        }
        if (this.editingCustomerId() === customer.id) {
          this.editingCustomerId.set(null);
        }
        this.success.set('Le profil client a été supprimé.');
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de supprimer ce client.'));
      },
    });
  }

  cancelEdit(): void {
    this.editingCustomerId.set(null);
    this.creatingCustomer.set(false);
    this.customerForm.reset({ firstName: '', lastName: '', email: '', phone: '' });
  }

  private loadEvents(): void {
    this.loading.set(true);
    this.api.search({ size: 50 }).subscribe({
      next: (page) => {
        this.events.set(page.content);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger le catalogue.'));
        this.loading.set(false);
      },
    });
  }

  private loadCustomers(): void {
    this.dataLoading.set(true);
    this.adminApi.customers({
      q: this.customerSearch(),
      page: this.customerPage(),
      size: this.listPageSize,
    }).subscribe({
      next: (result) => {
        this.customers.set(result.content);
        this.customerTotal.set(result.totalElements);
        this.dataLoading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger les profils clients.'));
        this.dataLoading.set(false);
      },
    });
  }

  private loadTickets(): void {
    this.dataLoading.set(true);
    this.adminApi.tickets({
      q: this.ticketSearch(),
      status: this.ticketStatus(),
      page: this.ticketPage(),
      size: this.listPageSize,
    }).subscribe({
      next: (result) => {
        this.tickets.set(result.content);
        this.ticketTotal.set(result.totalElements);
        this.dataLoading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger les billets.'));
        this.dataLoading.set(false);
      },
    });
  }

  private loadBookings(): void {
    this.dataLoading.set(true);
    this.adminApi.bookings({
      q: this.bookingSearch(),
      status: this.bookingStatus(),
      page: this.bookingPage(),
      size: this.listPageSize,
    }).subscribe({
      next: (result) => {
        this.bookings.set(result.content);
        this.bookingTotal.set(result.totalElements);
        this.dataLoading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger les réservations.'));
        this.dataLoading.set(false);
      },
    });
  }

  private loadNotifications(): void {
    this.dataLoading.set(true);
    this.adminApi.notifications({
      q: this.notificationSearch(),
      status: this.notificationStatus(),
      channel: this.notificationChannel(),
      page: this.notificationPage(),
      size: this.listPageSize,
    }).subscribe({
      next: (result) => {
        this.notifications.set(result.content);
        this.notificationTotal.set(result.totalElements);
        this.dataLoading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger les notifications.'));
        this.dataLoading.set(false);
      },
    });
  }

  saveConfigMessage(): void {
    if (this.configForm.invalid) {
      this.configForm.markAllAsTouched();
      return;
    }

    const message = this.configForm.controls.message.value.trim();
    this.saving.set(true);
    this.error.set(null);
    this.success.set(null);
    this.adminApi.updateConfigMessage(message).subscribe({
      next: (result) => {
        this.configMessage.set(result);
        this.configForm.controls.message.setValue(result.message);
        this.success.set('Message de configuration enregistré.');
        this.saving.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de modifier la configuration.'));
        this.saving.set(false);
      },
    });
  }

  private loadConfigMessage(): void {
    this.dataLoading.set(true);
    this.adminApi.configMessage().subscribe({
      next: (message) => {
        this.configMessage.set(message);
        this.configForm.controls.message.setValue(message.message);
        this.dataLoading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger la configuration.'));
        this.dataLoading.set(false);
      },
    });
  }
}
