export interface JournalLine {
  lineNo: number;
  side: 'DEBIT' | 'CREDIT';
  accountNo: string;
  accountName: string;
  amount: string;
}

export interface JournalEntry {
  journalEntryId: string;
  transactionType: 'DISBURSEMENT' | 'DISBURSEMENT_REVERSAL';
  valueDate: string;
  bookingDate: string;
  postedAt: string;
  status: 'POSTED' | 'PREVIEW';
  reference: Record<string, string>;
  lines: JournalLine[];
  totalDebit: string;
  totalCredit: string;
  reversalOf: string | null;
  /** A reversed entry keeps status POSTED; the UI reads this field to show the reversed label. */
  reversedBy: string | null;
  createdBy: string;
}

export interface Account {
  accountNo: string;
  accountName: string;
  accountType: 'ASSET' | 'LIABILITY' | 'REVENUE' | 'EXPENSE';
  normalBalance: 'DEBIT' | 'CREDIT';
  status: 'ACTIVE' | 'CLOSED';
  currency: string;
  totalDebit: string;
  totalCredit: string;
  balance: string;
}

export interface TrialBalanceRow {
  accountNo: string;
  accountName: string;
  totalDebit: string;
  totalCredit: string;
}

export interface TrialBalance {
  asOf: string;
  accounts: TrialBalanceRow[];
  grandTotalDebit: string;
  grandTotalCredit: string;
  balanced: boolean;
}
