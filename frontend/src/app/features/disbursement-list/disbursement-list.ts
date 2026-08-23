import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { DisbursementService } from '../../core/api/disbursement.service';
import { Disbursement, DisbursementStatus } from '../../core/models/disbursement.model';
import { MoneyPipe } from '../../shared/money.pipe';
import { STATUS_LABELS, StatusChip } from '../../shared/status-chip/status-chip';
import { CreateDisbursementDialog } from './create-disbursement-dialog';

const ALL_STATUSES: DisbursementStatus[] = [
  'PENDING',
  'APPROVED',
  'POSTING',
  'POSTED',
  'FAILED',
  'REJECTED',
  'REVERSED',
];

@Component({
  selector: 'app-disbursement-list',
  imports: [
    DatePipe,
    RouterLink,
    MatTableModule,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatDialogModule,
    MatProgressBarModule,
    MatTooltipModule,
    MoneyPipe,
    StatusChip,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './disbursement-list.html',
  styleUrl: './disbursement-list.scss',
})
export class DisbursementList {
  private readonly disbursements = inject(DisbursementService);
  private readonly dialog = inject(MatDialog);

  readonly statuses = ALL_STATUSES;
  readonly columns = [
    'disbursementId',
    'contractNo',
    'customerName',
    'amount',
    'status',
    'createdBy',
    'createdAt',
    'chevron',
  ];

  readonly rows = signal<Disbursement[]>([]);
  readonly total = signal<number | null>(null);
  readonly loading = signal(false);

  /**
   * Uses the string 'ALL' for "no filter" rather than null.
   *
   * Null reads as "nothing selected" and leaves the control blank, which makes the filter look broken.
   */
  readonly statusFilter = signal<DisbursementStatus | 'ALL'>('ALL');

  constructor() {
    this.reload();
  }

  labelOf(status: DisbursementStatus | 'ALL'): string {
    return status === 'ALL' ? 'Tất cả' : STATUS_LABELS[status];
  }

  reload(): void {
    const status = this.statusFilter();
    this.loading.set(true);

    this.disbursements.list({ status: status === 'ALL' ? null : status }).subscribe({
      next: (page) => {
        this.rows.set(page.content);
        this.total.set(page.totalElements);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  onStatusFilterChanged(status: DisbursementStatus | 'ALL'): void {
    this.statusFilter.set(status);
    this.reload();
  }

  /**
   * The create button is shown for both roles.
   *
   * The server has no rule about who may create a request — it only forbids approving your own.
   * Hiding the button per role would imply a rule that does not exist.
   */
  openCreateDialog(): void {
    this.dialog
      .open(CreateDisbursementDialog, { autoFocus: 'dialog' })
      .afterClosed()
      .subscribe((created?: Disbursement) => {
        if (created) {
          this.reload();
        }
      });
  }
}
