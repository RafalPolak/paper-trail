import { Routes } from '@angular/router';
import { autoLoginPartialRoutesGuard } from 'angular-auth-oidc-client';

/**
 * All pages. Each is loaded when somebody opens it, and all of them need a sign-in. What a role
 * may see is decided by the backend, not here.
 */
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
        path: 'applications',
        title: 'My applications | Paper Trail',
        loadComponent: () =>
          import('./features/applications/application-list').then((m) => m.ApplicationList),
      },
      {
        path: 'applications/new',
        title: 'Apply for a permit | Paper Trail',
        loadComponent: () =>
          import('./features/applications/application-form').then((m) => m.ApplicationForm),
      },
      {
        path: 'applications/:applicationId',
        title: 'Application | Paper Trail',
        loadComponent: () =>
          import('./features/applications/application-page').then((m) => m.ApplicationPage),
      },
      {
        path: 'applications/:applicationId/edit',
        title: 'Change your application | Paper Trail',
        loadComponent: () =>
          import('./features/applications/application-form').then((m) => m.ApplicationForm),
      },
      {
        path: 'cases',
        title: 'Cases | Paper Trail',
        loadComponent: () => import('./features/cases/case-list').then((m) => m.CaseList),
      },
      {
        path: 'cases/:applicationId',
        title: 'Case | Paper Trail',
        loadComponent: () => import('./features/cases/case-page').then((m) => m.CasePage),
      },
      {
        path: 'admin/processes',
        title: 'Processes | Paper Trail',
        loadComponent: () => import('./features/admin/process-list').then((m) => m.ProcessList),
      },
      {
        path: 'admin/processes/:processKey',
        title: 'Process | Paper Trail',
        loadComponent: () =>
          import('./features/admin/process-instances').then((m) => m.ProcessInstances),
      },
      {
        path: 'admin/cases/:businessKey',
        title: 'Case | Paper Trail',
        loadComponent: () => import('./features/admin/monitored-case').then((m) => m.MonitoredCase),
      },
      {
        path: 'admin/moratoriums',
        title: 'Moratoriums | Paper Trail',
        loadComponent: () => import('./features/admin/moratoriums').then((m) => m.Moratoriums),
      },
      {
        path: 'admin/renewals',
        title: 'Renewal reminders | Paper Trail',
        loadComponent: () => import('./features/admin/renewal-scans').then((m) => m.RenewalScans),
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
