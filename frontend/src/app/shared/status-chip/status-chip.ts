import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatChipsModule } from '@angular/material/chips';
import { DisbursementStatus } from '../../core/models/disbursement.model';

/** Status chip for a disbursement request, coloured by meaning group rather than per status. */
@Component({
  selector: 'app-status-chip',
  imports: [MatChipsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <mat-chip [class]="'status-chip status-' + tone()" [disableRipple]="true">
      {{ label() }}
    </mat-chip>
  `,
  styles: `
    /*
      Soft tint plus bold text in the same hue, rather than a solid fill with white text: in a table
      of many rows, seven blocks of solid colour drown out everything else in the row.
    */
    .status-chip {
      --mat-chip-container-shape-radius: 8px;
      --mat-chip-with-trailing-icon-trailing-space: 10px;
      --mat-chip-with-icon-leading-space: 10px;

      font-size: 12px;
      font-weight: 600;
      height: 26px;
    }
    .status-waiting {
      --mat-chip-elevated-container-color: #eceff3;
      --mat-chip-label-text-color: #45505e;
    }
    .status-running {
      --mat-chip-elevated-container-color: #fff2d9;
      --mat-chip-label-text-color: #8a5a00;
    }
    .status-done {
      --mat-chip-elevated-container-color: #dcf3e6;
      --mat-chip-label-text-color: #146c43;
    }
    .status-stopped {
      --mat-chip-elevated-container-color: #fde5e3;
      --mat-chip-label-text-color: #99251e;
    }
  `,
})
export class StatusChip {
  readonly status = input.required<DisbursementStatus>();

  readonly label = () => STATUS_LABELS[this.status()];
  readonly tone = () => TONES[this.status()];
}

/** Vietnamese status labels, shared by the chip and the list screen filter. */
export const STATUS_LABELS: Record<DisbursementStatus, string> = {
  PENDING: 'Chờ duyệt',
  APPROVED: 'Đã duyệt',
  POSTING: 'Đang hạch toán',
  POSTED: 'Đã hạch toán',
  FAILED: 'Thất bại',
  REJECTED: 'Từ chối',
  REVERSED: 'Đã huỷ',
};

/**
 * POSTING takes the warning tone, not the error tone: it means there is no certain answer from the
 * ledger yet, not that anything failed.
 */
const TONES: Record<DisbursementStatus, string> = {
  PENDING: 'waiting',
  APPROVED: 'running',
  POSTING: 'running',
  POSTED: 'done',
  FAILED: 'stopped',
  REJECTED: 'stopped',
  REVERSED: 'stopped',
};
