/**
 * Every amount is a string, never a number.
 *
 * JavaScript uses float64 for all numbers, so parsing money invites precision loss exactly where
 * none is allowed. The frontend only displays amounts; it never computes with them.
 */
export type DisbursementStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'POSTING'
  | 'POSTED'
  | 'FAILED'
  | 'REJECTED'
  | 'REVERSED';

export interface PreviewLine {
  lineNo: number;
  side: 'DEBIT' | 'CREDIT';
  accountNo: string;
  accountName: string;
  amount: string;
}

export interface Preview {
  lines: PreviewLine[];
  totalDebit: string;
  totalCredit: string;
}

export interface Disbursement {
  disbursementId: string;
  contractNo: string;
  customerName: string;
  customerAccountNo: string;
  amount: string;
  valueDate: string;
  status: DisbursementStatus;
  note: string | null;
  createdBy: string;
  createdAt: string;
  approvedBy: string | null;
  approvedAt: string | null;
  journalEntryId: string | null;
  errorCode: string | null;
  preview?: Preview;
}

export interface CreateDisbursement {
  contractNo: string;
  amount: string;
  customerAccountNo: string;
  valueDate: string;
  note?: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
}
