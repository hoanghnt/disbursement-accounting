import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', redirectTo: 'disbursements', pathMatch: 'full' },
  {
    path: 'disbursements',
    title: 'Lệnh giải ngân',
    loadComponent: () =>
      import('./features/disbursement-list/disbursement-list').then((m) => m.DisbursementList),
  },
  {
    path: 'disbursements/:id',
    title: 'Chi tiết lệnh giải ngân',
    loadComponent: () =>
      import('./features/disbursement-detail/disbursement-detail').then((m) => m.DisbursementDetail),
  },
  {
    path: 'ledger',
    title: 'Sổ cái',
    loadComponent: () => import('./features/ledger/ledger').then((m) => m.Ledger),
  },
  { path: '**', redirectTo: 'disbursements' },
];
