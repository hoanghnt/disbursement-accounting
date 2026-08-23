/**
 * API layer: controllers, DTOs, error handling.
 *
 * <p>User identity comes from the {@code X-User-Id} header. There is no authentication layer behind
 * it, so a missing header returns {@code 400 MISSING_USER_ID}, not {@code 401}.
 */
package com.example.disbursement.api;
