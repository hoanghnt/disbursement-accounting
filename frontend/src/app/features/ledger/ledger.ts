import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { forkJoin } from 'rxjs';
import { LedgerService } from '../../core/api/ledger.service';
import { Account, JournalEntry, TrialBalance } from '../../core/models/ledger.model';
import { MoneyPipe } from '../../shared/money.pipe';

@Component({
  selector: 'app-ledger',
  imports: [
    DatePipe,
    MatTableModule,
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    MatTooltipModule,
    MoneyPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './ledger.html',
  styleUrl: './ledger.scss',
})
export class Ledger {
  private readonly ledger = inject(LedgerService);

  /**
   * Entry id to highlight, taken from the `?entry=` query param.
   *
   * The request detail screen links here with the id it just produced, so nobody has to hunt for it.
   */
  readonly entry = input<string>();

  readonly trialBalance = signal<TrialBalance | null>(null);
  readonly accounts = signal<Account[]>([]);
  readonly entries = signal<JournalEntry[]>([]);
  readonly loading = signal(false);

  /**
   * The trial balance gets no per-account table of its own.
   *
   * `GET /reports/trial-balance` returns per-account `totalDebit`/`totalCredit`, but the balances
   * table below already shows those two columns plus the balance. Two near-identical tables would
   * only make the reader diff them. The trial balance keeps what is unique to it: the two grand
   * totals and the `balanced` flag.
   */
  readonly accountColumns = [
    'accountNo',
    'accountName',
    'normalBalance',
    'totalDebit',
    'totalCredit',
    'balance',
  ];

  readonly lineColumns = ['side', 'accountNo', 'accountName', 'amount'];

  constructor() {
    this.reload();
  }

  reload(): void {
    this.loading.set(true);
    forkJoin({
      trialBalance: this.ledger.trialBalance(),
      accounts: this.ledger.accounts(),
      entries: this.ledger.journalEntries(),
    }).subscribe({
      next: (result) => {
        this.trialBalance.set(result.trialBalance);
        this.accounts.set(result.accounts);
        this.entries.set(result.entries.content);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  /** Vietnamese label for the transaction type; the ledger has only two. */
  transactionLabel(entry: JournalEntry): string {
    return entry.transactionType === 'DISBURSEMENT' ? 'Giải ngân' : 'Đảo giải ngân';
  }

  /** Reference is a free-form map; render it as key-value pairs in a stable order. */
  referenceOf(entry: JournalEntry): { key: string; value: string }[] {
    return Object.keys(entry.reference ?? {})
      .sort()
      .map((key) => ({ key, value: entry.reference[key] }));
  }
}
