import { HttpErrorResponse } from '@angular/common/http';
import { apiErrorMessage, isNotFoundError } from './api-error';

describe('apiErrorMessage', () => {
  it('uses the API detail message when available', () => {
    const error = new HttpErrorResponse({
      status: 404,
      error: { detail: 'Event 7 not found' },
    });

    expect(apiErrorMessage(error, 'Fallback')).toBe('Event 7 not found');
  });

  it('identifies not-found responses so optional details can be omitted', () => {
    expect(isNotFoundError(new HttpErrorResponse({ status: 404 }))).toBe(true);
    expect(isNotFoundError(new HttpErrorResponse({ status: 500 }))).toBe(false);
    expect(isNotFoundError(new Error('not found'))).toBe(false);
  });
});
