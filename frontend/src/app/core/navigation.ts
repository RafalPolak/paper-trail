import { Me } from '../api/models';

export interface Destination {
  path: string;
  label: string;
}

const INBOX: Destination = { path: '/inbox', label: 'Inbox' };
const APPLICATIONS: Destination = { path: '/applications', label: 'My applications' };
const ENQUIRIES: Destination = { path: '/enquiries', label: 'My questions' };
const PROFILE: Destination = { path: '/profile', label: 'My profile' };

/** Where this user can go. The first entry is where they start. */
export function destinationsFor({ roles, groups }: Me): Destination[] {
  return [
    // Tasks reach people through their groups. Board members get theirs assigned by name.
    ...(groups.length > 0 ? [INBOX] : []),
    ...(roles.includes('APPLICANT') ? [APPLICATIONS, ENQUIRIES, PROFILE] : []),
  ];
}
