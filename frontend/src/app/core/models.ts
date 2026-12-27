export interface EventSummary {
  id: number;
  title: string;
  summary: string;
  startsAt: string;
  city: string;
  venueName: string;
  category: string;
  startingPrice: number | null;
  available: boolean;
}

export interface EventDetail {
  id: number;
  title: string;
  summary: string;
  description: string;
  startsAt: string;
  endsAt: string;
  organizer: string;
  venue: {
    name: string;
    city: string;
    address: string;
    capacity: number;
  };
  category: string;
  ticketTiers: TicketTier[];
}

export interface EventCreationOptions {
  categories: Array<{ id: number; name: string }>;
  venues: Array<{ id: number; name: string; city: string; address: string; capacity: number }>;
}

export type ManagedEventStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED' | 'CANCELLED' | 'ARCHIVED';

export interface ManagedEvent {
  id: number;
  title: string;
  summary: string;
  description: string;
  startsAt: string;
  endsAt: string | null;
  organizer: string;
  city: string;
  status: ManagedEventStatus;
}

export interface EventUpdateRequest {
  title: string;
  summary: string;
  description: string;
  startsAt: string;
  endsAt: string | null;
  organizer: string;
}

export interface CreateEventRequest {
  title: string;
  summary: string;
  description: string;
  startsAt: string;
  endsAt: string | null;
  organizer: string;
  venueId: number;
  categoryId: number;
  ticketTiers: Array<{ name: string; price: number; capacity: number }>;
}

export interface TicketTier {
  id: number;
  name: string;
  price: number;
  capacity: number;
  availableCapacity: number;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type BookingStatus = 'PENDING_PAYMENT' | 'CONFIRMED' | 'EXPIRED' | 'CANCELLED' | 'REFUND_PENDING' | 'REFUNDED';

export interface Booking {
  id: number;
  bookingReference: string;
  customerId: number;
  eventId: number;
  eventTitle: string;
  ticketTierId: number | null;
  tierName: string;
  unitPrice: number;
  totalPrice: number;
  quantity: number;
  status: BookingStatus;
  createdAt: string;
  expiresAt: string;
}

export interface CreateBookingRequest {
  eventId: number;
  quantity: number;
  ticketTierId: number | null;
  idempotencyKey: string;
}

export interface CustomerProfile {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  createdAt: string;
}

export interface CustomerRequest {
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
}

export interface Ticket {
  id: string;
  bookingReference: string;
  ticketCode: string;
  ticketNumber: number;
  ticketCount: number;
  status: 'VALID' | 'USED' | 'CANCELLED';
  issuedAt: string;
}

export interface TicketValidationResponse {
  ticketCode: string;
  result: 'VALIDATED' | 'ALREADY_USED' | 'CANCELLED' | 'BOOKING_NOT_CONFIRMED' | 'INVALID';
  message: string;
}

export interface Notification {
  id: number;
  eventId: string;
  aggregateId: string;
  recipient: string;
  channel: 'EMAIL' | 'TELEGRAM' | 'SMS';
  subject: string;
  content: string;
  status: 'SENT' | 'FAILED';
  createdAt: string;
}

export interface PaymentResult {
  paymentId: string;
  bookingReference: string;
  amount: number;
  currency: 'MAD';
  status: 'SIMULATED';
  mode: 'DEMO';
}

export interface TelegramLink {
  code: string;
  expiresAt: string;
  instructions: string;
}

export interface AdminConfigMessage {
  message: string;
}
