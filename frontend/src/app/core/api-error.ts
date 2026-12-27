import { HttpErrorResponse } from '@angular/common/http';

export function apiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    const body: unknown = error.error;
    if (typeof body === 'object' && body !== null && 'detail' in body) {
      const detail = body.detail;
      if (typeof detail === 'string' && detail.trim()) {
        return detail;
      }
    }
    if (error.status === 0) {
      return 'Impossible de joindre TicketFlow. Vérifiez que les services sont démarrés.';
    }
  }
  return fallback;
}

export function isNotFoundError(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 404;
}
