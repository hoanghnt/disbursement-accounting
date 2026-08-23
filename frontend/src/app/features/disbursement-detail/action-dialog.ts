import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface ActionDialogData {
  title: string;
  /** Sentence describing what the action will do, shown above the input. */
  description: string;
  label: string;
  confirmLabel: string;
  /** Reject and reverse require a reason; an approval comment does not. */
  required: boolean;
  danger: boolean;
}

/**
 * Confirmation dialog with a reason field, reused for approve / reject / reverse.
 *
 * The three actions differ only in their labels and in whether the reason is mandatory, so three
 * separate components would exist purely to vary a few strings.
 */
@Component({
  selector: 'app-action-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>

    <mat-dialog-content>
      <p class="description">{{ data.description }}</p>
      <mat-form-field appearance="outline" class="field">
        <mat-label>{{ data.label }}</mat-label>
        <textarea matInput rows="3" [formControl]="text" cdkFocusInitial></textarea>
        @if (text.hasError('required')) {
          <mat-error>Bắt buộc nhập</mat-error>
        }
      </mat-form-field>
    </mat-dialog-content>

    <mat-dialog-actions align="end">
      <button matButton (click)="dialogRef.close()">Đóng</button>
      <button
        matButton="filled"
        [class.danger]="data.danger"
        [disabled]="text.invalid"
        (click)="confirm()">
        {{ data.confirmLabel }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .description {
      margin: 0 0 16px;
      color: var(--mat-sys-on-surface-variant);
      max-width: 420px;
    }
    .field {
      width: 100%;
      min-width: 420px;
    }
    .danger {
      --mat-button-filled-container-color: #b3261e;
      --mat-button-filled-label-text-color: #fff;
    }
  `,
})
export class ActionDialog {
  readonly dialogRef = inject(MatDialogRef<ActionDialog, string>);
  readonly data = inject<ActionDialogData>(MAT_DIALOG_DATA);

  readonly text = new FormControl('', {
    nonNullable: true,
    validators: this.data.required ? [Validators.required] : [],
  });

  confirm(): void {
    if (this.text.invalid) {
      return;
    }
    this.dialogRef.close(this.text.value.trim());
  }
}
