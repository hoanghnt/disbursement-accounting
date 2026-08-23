import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Page } from '../models/disbursement.model';
import { Account, JournalEntry, TrialBalance } from '../models/ledger.model';

/** Calls ledger-service (port 8082 through the dev proxy). Read-only: the UI never writes to the ledger. */
@Injectable({ providedIn: 'root' })
export class LedgerService {
  private readonly http = inject(HttpClient);

  journalEntries(filter: { from?: string | null; to?: string | null; accountNo?: string | null } = {}): Observable<Page<JournalEntry>> {
    let params = new HttpParams();
    if (filter.from) {
      params = params.set('from', filter.from);
    }
    if (filter.to) {
      params = params.set('to', filter.to);
    }
    if (filter.accountNo) {
      params = params.set('accountNo', filter.accountNo);
    }
    return this.http.get<Page<JournalEntry>>('/api/v1/journal-entries', { params });
  }

  accounts(): Observable<Account[]> {
    return this.http.get<Account[]>('/api/v1/accounts');
  }

  trialBalance(): Observable<TrialBalance> {
    return this.http.get<TrialBalance>('/api/v1/reports/trial-balance');
  }
}
