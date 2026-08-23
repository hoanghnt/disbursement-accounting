import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { DisbursementService } from '../../core/api/disbursement.service';
import { Disbursement } from '../../core/models/disbursement.model';
import { UserContextStore } from '../../core/state/user-context.store';
import { MoneyPipe } from '../../shared/money.pipe';
import { StatusChip } from '../../shared/status-chip/status-chip';
import { ActionDialog, ActionDialogData } from './action-dialog';

@Component({
  selector: 'app-disbursement-detail',
  imports: [
    DatePipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatTableModule,
    MatDialogModule,
    MatProgressBarModule,
    MatTooltipModule,
    MoneyPipe,
    StatusChip,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './disbursement-detail.html',
  styleUrl: './disbursement-detail.scss',
})
export class DisbursementDetail {
  private readonly disbursements = inject(DisbursementService);
  private readonly dialog = inject(MatDialog);
  private readonly userContext = inject(UserContextStore);

  /** Bound from the route's `:id` segment by `withComponentInputBinding()`. */
  readonly id = input.required<string>();

  readonly detail = signal<Disbursement | null>(null);
  readonly loading = signal(false);
  readonly busy = signal(false);

  readonly previewColumns = ['lineNo', 'side', 'accountNo', 'accountName', 'amount'];

  readonly isPending = computed(() => this.detail()?.status === 'PENDING');
  readonly canRetry = computed(() => this.detail()?.status === 'POSTING');
  readonly canReverse = computed(() => this.detail()?.status === 'POSTED');

  /** The viewer is the person who created this request. */
  readonly isOwnRequest = computed(
    () => this.detail()?.createdBy === this.userContext.userId(),
  );

  /**
   * Approve / Reject show only when the viewer is **not** the creator.
   *
   * This mirrors BR-07 in the UI; it is not where the rule is enforced. The server checks
   * independently and answers `SELF_APPROVAL_NOT_ALLOWED` to anyone calling the API directly. The
   * UI simply avoids inviting a click that is certain to fail.
   */
  readonly canDecide = computed(() => this.isPending() && !this.isOwnRequest());

  constructor() {
    // effect, not a one-off call: re-runs when id() changes, so navigating between requests
    // reloads even when Angular reuses the component instance.
    effect(() => this.load(this.id()));
  }

  load(disbursementId: string): void {
    this.loading.set(true);
    this.disbursements.detail(disbursementId).subscribe({
      next: (found) => {
        this.detail.set(found);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  approve(): void {
    this.runWithReason(
      {
        title: 'Duyệt lệnh giải ngân',
        description:
          'Duyệt xong hệ thống sẽ gửi bút toán sang sổ cái ngay. Bút toán đã ghi thì không xoá được, chỉ đảo được.',
        label: 'Ghi chú duyệt',
        confirmLabel: 'Duyệt',
        required: false,
        danger: false,
      },
      (comment) => this.disbursements.approve(this.id(), comment),
    );
  }

  reject(): void {
    this.runWithReason(
      {
        title: 'Từ chối lệnh giải ngân',
        description: 'Lệnh chuyển sang trạng thái Từ chối và không ghi sổ. Đây là trạng thái cuối.',
        label: 'Lý do từ chối',
        confirmLabel: 'Từ chối',
        required: true,
        danger: true,
      },
      (reason) => this.disbursements.reject(this.id(), reason),
    );
  }

  reverse(): void {
    this.runWithReason(
      {
        title: 'Huỷ lệnh đã hạch toán',
        description:
          'Sổ cái sẽ sinh một bút toán đảo mới. Bút toán gốc vẫn nằm nguyên trong sổ — sổ cái chỉ ghi thêm, không bao giờ sửa.',
        label: 'Lý do huỷ',
        confirmLabel: 'Huỷ lệnh',
        required: true,
        danger: true,
      },
      (reason) => this.disbursements.reverse(this.id(), reason),
    );
  }

  /**
   * Retries a request stuck in POSTING.
   *
   * Asks for no confirmation: the backend calls the ledger with the same idempotency key, so any
   * number of clicks still yields exactly one entry.
   */
  retry(): void {
    this.run(this.disbursements.retry(this.id()));
  }

  private runWithReason(
    data: ActionDialogData,
    action: (text: string) => Observable<Disbursement>,
  ): void {
    this.dialog
      .open(ActionDialog, { data, autoFocus: 'dialog' })
      .afterClosed()
      .subscribe((text?: string) => {
        if (text !== undefined) {
          this.run(action(text));
        }
      });
  }

  /**
   * After each action, reload the detail instead of using the response body.
   *
   * Approve and reverse responses carry no `preview` block, yet the new status decides which
   * buttons remain visible. One extra call buys a screen that always matches the server.
   */
  private run(action: Observable<Disbursement>): void {
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.load(this.id());
      },
      // The interceptor already showed the message; here we only unlock the buttons.
      error: () => this.busy.set(false),
    });
  }
}
