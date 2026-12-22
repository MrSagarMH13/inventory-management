import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { clientError, toApiError } from './api-error.mapper';
import { isApiError } from '../models/api-error.model';

describe('toApiError', () => {
  it('maps the backend error contract', () => {
    const error = toApiError(
      new HttpErrorResponse({
        status: 409,
        error: { code: 'DUPLICATE_FILE', message: 'Already processed', details: [{ code: 'DUPLICATE_FILE', message: 'x' }], totalErrors: 1, requestId: 'r-1', path: '/api/v1/imports' },
      }),
    );
    expect(error).toEqual({ status: 409, code: 'DUPLICATE_FILE', message: 'Already processed', details: [{ code: 'DUPLICATE_FILE', message: 'x' }], totalErrors: 1, requestId: 'r-1', path: '/api/v1/imports', timestamp: undefined });
  });

  it('parses string bodies and falls back to the response header request id', () => {
    const error = toApiError(new HttpErrorResponse({ status: 400, error: '{"code":"BAD_REQUEST","message":"Nope"}', headers: new HttpHeaders({ 'X-Request-Id': 'h-1' }) }));
    expect(error.code).toBe('BAD_REQUEST');
    expect(error.requestId).toBe('h-1');
    expect(error.totalErrors).toBe(0);
  });

  it('handles bodies that are not JSON', () => {
    const error = toApiError(new HttpErrorResponse({ status: 502, statusText: 'Bad Gateway', error: '<html>' }));
    expect(error).toMatchObject({ status: 502, code: 'UNKNOWN_ERROR', message: 'Bad Gateway', details: [] });
  });

  it('maps network failures', () => {
    expect(toApiError(new HttpErrorResponse({ status: 0 })).code).toBe('NETWORK_ERROR');
  });

  it('maps plain errors and passes ApiErrors through', () => {
    expect(toApiError(new Error('boom'))).toMatchObject({ status: -1, code: 'UNKNOWN_ERROR', message: 'boom' });
    expect(toApiError('weird').message).toBe('Unexpected error.');
    const existing = clientError('X', 'y');
    expect(toApiError(existing)).toBe(existing);
  });

  it('builds client errors with details', () => {
    const error = clientError('CLIENT', 'msg', [{ code: 'A', message: 'b' }]);
    expect(isApiError(error)).toBe(true);
    expect(error.totalErrors).toBe(1);
    expect(isApiError({ code: 'x' })).toBe(false);
    expect(isApiError(null)).toBe(false);
  });
});
