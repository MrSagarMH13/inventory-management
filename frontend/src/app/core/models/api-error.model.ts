/** One field/row level problem – same shape as the backend ErrorDetail. */
export interface ErrorDetail {
  row?: number;
  column?: string;
  field?: string;
  rejectedValue?: string;
  code: string;
  message: string;
}

/** Normalised error used everywhere in the UI (backend ApiErrorResponse + client errors). */
export interface ApiError {
  status: number;
  code: string;
  message: string;
  details: ErrorDetail[];
  totalErrors: number;
  requestId?: string;
  path?: string;
  timestamp?: string;
}

/** Error codes produced by the frontend itself. */
export const CLIENT_ERROR_CODES = {
  network: 'NETWORK_ERROR',
  unknown: 'UNKNOWN_ERROR',
  clientValidation: 'CLIENT_VALIDATION_FAILED',
  duplicateFile: 'DUPLICATE_FILE',
} as const;

export function isApiError(value: unknown): value is ApiError {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as ApiError).code === 'string' &&
    typeof (value as ApiError).status === 'number' &&
    Array.isArray((value as ApiError).details)
  );
}
