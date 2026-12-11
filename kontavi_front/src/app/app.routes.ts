import { Routes } from '@angular/router';

export const rutas: Routes = [
  { path: '', title: 'Kontavi · Resumen', loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard) },
  { path: 'wallets', title: 'Kontavi · Wallets', loadComponent: () => import('./features/wallets/wallets').then((m) => m.Wallets) },
  { path: 'importar', title: 'Kontavi · Importar', loadComponent: () => import('./features/importar/importar').then((m) => m.Importar) },
  { path: 'reportes', title: 'Kontavi · Reportes', loadComponent: () => import('./features/reportes/reportes').then((m) => m.Reportes) },
  { path: '**', redirectTo: '' },
];
