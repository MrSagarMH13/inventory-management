import { HttpErrorResponse } from '@angular/common/http';
import { ApiError, CLIENT_ERROR_CODES, ErrorDetail, isApiError } from '../models/api-error.model';
import { REQUEST_ID_HEADER } from '../config/api.config';

interface BackendErrorBody {
  code?: string;
  message?: string;
  details?: ErrorDetail[];
  totalErrors?: number;
  requestId?: string;
  path?: string;
  timestamp?: string;
}

/**
 * Converts anything thrown by HttpClient (or our own code) into an {@link ApiError}.
 * The single place that knows the backend error contract.
 */
export function toApiError(error: unknown): ApiError {
  if (isApiError(error)) {
    return error;
  }
  if (error instanceof HttpErrorResponse) {
    const body = parseBody(error.error);
    if (error.status === 0) {
      return build(0, CLIENT_ERROR_CODES.network, 'Cannot reach the server. Check your connection and try again.');
    }
    const details = Array.isArray(body?.details) ? body.details : [];
    return {
      status: error.status,
      code: body?.code ?? CLIENT_ERROR_CODES.unknown,
      message: body?.message ?? (error.statusText || 'Unexpected error.'),
      details,
      totalErrors: body?.totalErrors ?? details.length,
      requestId: body?.requestId ?? error.headers?.get(REQUEST_ID_HEADER) ?? undefined,
      path: body?.path,
      timestamp: body?.timestamp,
    };
  }
  const message = error instanceof Error ? error.message : 'Unexpected error.';
  return build(-1, CLIENT_ERROR_CODES.unknown, message);
}

export function clientError(code: string, message: string, details: ErrorDetail[] = []): ApiError {
  return { ...build(-1, code, message), details, totalErrors: details.length };
}

function build(status: number, code: string, message: string): ApiError {
  return { status, code, message, details: [], totalErrors: 0 };
}

function parseBody(raw: unknown): BackendErrorBody | null {
  if (raw && typeof raw === 'object' && !(raw instanceof Blob) && !(raw instanceof ArrayBuffer)) {
    return raw as BackendErrorBody;
  }
  if (typeof raw === 'string') {
    try {
      return JSON.parse(raw) as BackendErrorBody;
    } catch {
      return null;
    }
  }
  return null;
}
