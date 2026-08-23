import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { DisbursementService } from '../../core/api/disbursement.service';
import { ContractStatus, LoanContract } from '../../core/models/contract.model';
import { MoneyPipe } from '../../shared/money.pipe';

/** Vietnamese labels for contract status; the value sent to the server stays the original enum. */
const CONTRACT_STATUS_LABELS: Record<ContractStatus, string> = {
  DRAFT: 'Chưa duyệt',
  APPROVED: 'Đã duyệt',
  CLOSED: 'Đã đóng',
};

@Component({
  selector: 'app-create-disbursement-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MoneyPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './create-disbursement-dialog.html',
  styles: `
    .form {
      display: flex;
      flex-direction: column;
      gap: 10px;
      min-width: 460px;
      padding-top: 10px;
    }
    .amount-hint {
      font-variant-numeric: tabular-nums;
      font-weight: 500;
    }
  `,
})
export class CreateDisbursementDialog {
  private readonly dialogRef = inject(MatDialogRef<CreateDisbursementDialog>);
  private readonly disbursements = inject(DisbursementService);
  private readonly formBuilder = inject(FormBuilder);

  readonly contracts = signal<LoanContract[]>([]);
  readonly submitting = signal(false);

  readonly form = this.formBuilder.nonNullable.group({
    contractNo: ['', Validators.required],
    customerAccountNo: ['', Validators.required],
    amount: ['', [Validators.required, Validators.pattern(/^\d+$/)]],
    valueDate: [today(), Validators.required],
    note: [''],
  });

  constructor() {
    this.disbursements.contracts().subscribe((contracts) => this.contracts.set(contracts));
  }

  /**
   * The list keeps every contract, DRAFT and CLOSED included.
   *
   * Filtering here would hide the rule: picking an unapproved contract and getting back
   * `CONTRACT_NOT_APPROVED` is step 8 of the demo script. The rule lives on the server, and the UI
   * does not pretend to replace it.
   */
  onContractSelected(contractNo: string): void {
    const contract = this.contracts().find((item) => item.contractNo === contractNo);
    if (contract) {
      this.form.patchValue({ customerAccountNo: contract.customerAccountNo });
    }
  }

  statusLabel(status: ContractStatus): string {
    return CONTRACT_STATUS_LABELS[status];
  }

  selectedContractLabel(): string {
    const contract = this.contracts().find(
      (item) => item.contractNo === this.form.controls.contractNo.value,
    );
    return contract ? `${contract.contractNo} — ${contract.customerName}` : '';
  }

  submit(): void {
    if (this.form.invalid || this.submitting()) {
      return;
    }
    this.submitting.set(true);

    const value = this.form.getRawValue();
    this.disbursements
      .create({
        contractNo: value.contractNo,
        amount: value.amount,
        customerAccountNo: value.customerAccountNo,
        valueDate: value.valueDate,
        note: value.note || undefined,
      })
      .subscribe({
        next: (created) => this.dialogRef.close(created),
        // The interceptor already showed the message; here we only unlock the button so the user can fix the input.
        error: () => this.submitting.set(false),
      });
  }

  cancel(): void {
    this.dialogRef.close();
  }
}

function today(): string {
  const now = new Date();
  const month = `${now.getMonth() + 1}`.padStart(2, '0');
  const day = `${now.getDate()}`.padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}
