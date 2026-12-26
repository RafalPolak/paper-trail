import { FIONA } from './auth/session.testing';
import { destinationsFor } from './navigation';

describe('destinationsFor', () => {
  const paths = (me: Partial<typeof FIONA>) =>
    destinationsFor({ ...FIONA, ...me }).map(({ path }) => path);

  it('sends staff to the inbox and applicants to their questions', () => {
    expect(paths({ groups: ['engineers'], roles: ['ENGINEER'] })).toEqual(['/inbox']);
    expect(paths({ groups: ['clerks'], roles: ['CLERK'] })).toEqual(['/inbox', '/cases']);
    expect(paths({ groups: ['appeals-board'], roles: ['APPEALS_BOARD'] })).toEqual([
      '/inbox',
      '/cases',
    ]);
    expect(paths({ groups: [], roles: ['APPLICANT'] })).toEqual([
      '/applications',
      '/enquiries',
      '/profile',
    ]);
  });

  it('lets administrators look after the reminders', () => {
    expect(paths({ groups: [], roles: ['ADMIN'] })).toEqual(['/admin/renewals']);
  });

  it('knows nothing for users without work', () => {
    expect(paths({ groups: [], roles: ['INSPECTOR'] })).toEqual([]);
  });
});
