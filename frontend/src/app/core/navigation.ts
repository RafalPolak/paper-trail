import { Me, Role } from '../api/models';

/** An entry of the main navigation. */
export interface Destination {
  path: string;
  label: string;
}

const INBOX: Destination = { path: '/inbox', label: 'Inbox' };
const CASES: Destination = { path: '/cases', label: 'Cases' };
const PROCESSES: Destination = { path: '/admin/processes', label: 'Processes' };
const MORATORIUMS: Destination = { path: '/admin/moratoriums', label: 'Moratoriums' };
const RENEWALS: Destination = { path: '/admin/renewals', label: 'Renewals' };
const APPLICATIONS: Destination = { path: '/applications', label: 'My applications' };
const ENQUIRIES: Destination = { path: '/enquiries', label: 'My questions' };
const PROFILE: Destination = { path: '/profile', label: 'My profile' };

/** Who needs whole case files for their work. The backend checks the same roles. */
const CASE_STAFF: Role[] = [
  'CLERK',
  'DEPT_REVIEWER',
  'CASE_OFFICER',
  'SUPERVISOR',
  'APPEALS_BOARD',
  'APPEALS_CHAIR',
];

/** Where this user can go. The first entry is where they start. */
export function destinationsFor({ roles, groups }: Me): Destination[] {
  return [
    // Tasks reach people through their groups. Board members get theirs assigned by name.
    ...(groups.length > 0 ? [INBOX] : []),
    ...(roles.some((role) => CASE_STAFF.includes(role)) ? [CASES] : []),
    ...(roles.includes('ADMIN') ? [PROCESSES, RENEWALS, MORATORIUMS] : []),
    ...(roles.includes('APPLICANT') ? [APPLICATIONS, ENQUIRIES, PROFILE] : []),
  ];
}
