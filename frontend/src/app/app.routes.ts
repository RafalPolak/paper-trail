import { Routes } from '@angular/router';
import { autoLoginPartialRoutesGuard } from 'angular-auth-oidc-client';

export const routes: Routes = [
  {
    path: '',
    canActivate: [autoLoginPartialRoutesGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Paper Trail',
        loadComponent: () => import('./features/home/home').then(({ Home }) => Home),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
