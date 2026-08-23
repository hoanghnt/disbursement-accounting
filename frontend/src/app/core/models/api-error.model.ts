/** Shared error shape for both services (contract doc 03 §0.4). */
export interface ApiError {
  code: string;
  message: string;
  field?: string;
  traceId: string;
}
