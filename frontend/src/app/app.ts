import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { UserContextStore, UserRole } from './core/state/user-context.store';

/** The two fixed users of the system (contract doc 03 §0.3). */
const ROLES: { id: UserRole; label: string }[] = [
  { id: 'maker01', label: 'Người tạo' },
  { id: 'checker01', label: 'Người duyệt' },
];

@Component({
  selector: 'app-root',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatToolbarModule,
    MatButtonModule,
    MatMenuModule,
    MatIconModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  private readonly userContext = inject(UserContextStore);

  readonly userId = this.userContext.userId;
  readonly roles = ROLES;

  readonly roleLabel = computed(
    () => ROLES.find((role) => role.id === this.userId())?.label ?? '',
  );

  switchRole(role: UserRole): void {
    this.userContext.switchTo(role);
  }
}
