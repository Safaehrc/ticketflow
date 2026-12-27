import { Routes } from '@angular/router';
import { adminGuard } from './core/auth/admin.guard';
import { authGuard } from './core/auth/auth.guard';
import { clientGuard } from './core/auth/client.guard';
import { organizerGuard } from './core/auth/organizer.guard';

export const routes: Routes = [
  {
    path: '',
    title: 'Découvrir les événements | TicketFlow',
    loadComponent: () => import('./pages/event-list/event-list.component').then((m) => m.EventListComponent),
  },
  {
    path: 'evenements/:id',
    title: 'Événement | TicketFlow',
    loadComponent: () =>
      import('./pages/event-detail/event-detail.component').then((m) => m.EventDetailComponent),
  },
  {
    path: 'admin',
    title: 'Administration | TicketFlow',
    canActivate: [adminGuard],
    loadComponent: () => import('./pages/admin/admin.component').then((m) => m.AdminComponent),
  },
  {
    path: 'assistant',
    title: 'Assistant TicketFlow',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./pages/assistant/assistant.component').then((m) => m.AssistantComponent),
  },
  {
    path: 'organisateur',
    title: 'Suivi des réservations | TicketFlow',
    canActivate: [organizerGuard],
    loadComponent: () =>
      import('./pages/organizer/organizer.component').then((m) => m.OrganizerComponent),
  },
  {
    path: 'mon-espace',
    title: 'Mon espace | TicketFlow',
    canActivate: [clientGuard],
    loadComponent: () =>
      import('./pages/my-account/my-account.component').then((m) => m.MyAccountComponent),
  },
  {
    path: 'mes-billets',
    title: 'Mes billets | TicketFlow',
    canActivate: [clientGuard],
    loadComponent: () =>
      import('./pages/my-tickets/my-tickets.component').then((m) => m.MyTicketsComponent),
  },
  {
    path: 'mes-reservations',
    title: 'Mes réservations | TicketFlow',
    canActivate: [clientGuard],
    loadComponent: () =>
      import('./pages/my-bookings/my-bookings.component').then((m) => m.MyBookingsComponent),
  },
  { path: '**', redirectTo: '' },
];
