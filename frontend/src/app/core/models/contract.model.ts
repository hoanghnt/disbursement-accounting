export type ContractStatus = 'DRAFT' | 'APPROVED' | 'CLOSED';

export interface LoanContract {
  contractNo: string;
  customerName: string;
  customerAccountNo: string;
  limitAmount: string;
  status: ContractStatus;
  disbursed: boolean;
}
