import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { LoanContract } from '../models/contract.model';
import {
  CreateDisbursement,
  Disbursement,
  DisbursementStatus,
  Page,
} from '../models/disbursement.model';

/** Calls disbursement-service (port 8081 through the dev proxy). */
@Injectable({ providedIn: 'root' })
export class DisbursementService {
  private readonly http = inject(HttpClient);

  private readonly base = '/api/v1/disbursements';

  contracts(): Observable<LoanContract[]> {
    return this.http.get<LoanContract[]>('/api/v1/contracts');
  }

  list(filter: { status?: DisbursementStatus | null; contractNo?: string | null } = {}): Observable<Page<Disbursement>> {
    let params = new HttpParams();
    if (filter.status) {
      params = params.set('status', filter.status);
    }
    if (filter.contractNo) {
      params = params.set('contractNo', filter.contractNo);
    }
    return this.http.get<Page<Disbursement>>(this.base, { params });
  }

  detail(disbursementId: string): Observable<Disbursement> {
    return this.http.get<Disbursement>(`${this.base}/${disbursementId}`);
  }

  create(request: CreateDisbursement): Observable<Disbursement> {
    return this.http.post<Disbursement>(this.base, request);
  }

  approve(disbursementId: string, comment: string): Observable<Disbursement> {
    return this.http.post<Disbursement>(`${this.base}/${disbursementId}/approve`, { comment });
  }

  reject(disbursementId: string, reason: string): Observable<Disbursement> {
    return this.http.post<Disbursement>(`${this.base}/${disbursementId}/reject`, { reason });
  }

  /** Retries a request stuck in POSTING; the backend reuses the same idempotency key. */
  retry(disbursementId: string): Observable<Disbursement> {
    return this.http.post<Disbursement>(`${this.base}/${disbursementId}/retry`, {});
  }

  reverse(disbursementId: string, reason: string): Observable<Disbursement> {
    return this.http.post<Disbursement>(`${this.base}/${disbursementId}/reverse`, { reason });
  }
}
