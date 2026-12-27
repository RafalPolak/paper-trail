import { Role } from '../../api/models';

/** What people call the roles. */
export const ROLE_LABELS: Record<Role, string> = {
  APPLICANT: 'Applicant',
  CLERK: 'Clerk',
  INSPECTOR: 'Inspector',
  ENGINEER: 'Structural engineer',
  DEPT_REVIEWER: 'Department reviewer',
  CASE_OFFICER: 'Case officer',
  SUPERVISOR: 'Supervisor',
  APPEALS_BOARD: 'Appeals board member',
  APPEALS_CHAIR: 'Appeals chair',
  ADMIN: 'Administrator',
};
