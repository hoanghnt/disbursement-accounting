import { Injectable, computed, signal } from '@angular/core';

export type UserRole = 'maker01' | 'checker01';

/**
 * The role currently selected in the header.
 *
 * There is no login screen and no JWT: identity is a value the user picks, which an interceptor
 * attaches as `X-User-Id` on every request. A signal rather than a state library — the entire
 * global state of this app is one string.
 */
@Injectable({ providedIn: 'root' })
export class UserContextStore {
  private readonly currentUserId = signal<UserRole>('maker01');

  readonly userId = this.currentUserId.asReadonly();
  readonly isMaker = computed(() => this.currentUserId() === 'maker01');
  readonly isChecker = computed(() => this.currentUserId() === 'checker01');

  switchTo(role: UserRole): void {
    this.currentUserId.set(role);
  }
}
