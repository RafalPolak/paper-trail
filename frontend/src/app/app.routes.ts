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
        loadComponent: () => import('./features/home/home').then((m) => m.Home),
      },
      {
        path: 'inbox',
        title: 'Inbox | Paper Trail',
        loadComponent: () => import('./features/inbox/inbox').then((m) => m.Inbox),
      },
      {
        path: 'tasks/:taskId',
        title: 'Task | Paper Trail',
        loadComponent: () => import('./features/tasks/task-page').then((m) => m.TaskPage),
      },
      {
        path: 'profile',
        title: 'My profile | Paper Trail',
        loadComponent: () => import('./features/profile/profile-page').then((m) => m.ProfilePage),
      },
      {
        path: 'enquiries',
        title: 'My questions | Paper Trail',
        loadComponent: () => import('./features/enquiries/enquiry-list').then((m) => m.EnquiryList),
      },
      {
        path: 'enquiries/new',
        title: 'Ask a question | Paper Trail',
        loadComponent: () => import('./features/enquiries/new-enquiry').then((m) => m.NewEnquiry),
      },
      {
        path: 'enquiries/:enquiryId',
        title: 'Question | Paper Trail',
        loadComponent: () => import('./features/enquiries/enquiry-page').then((m) => m.EnquiryPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
