import { DocumentType, IdentityFinding } from '../api/models';

/** What people call their identity documents. */
export const DOCUMENT_LABELS: Record<DocumentType, string> = {
  IDENTITY_CARD: 'Identity card',
  PASSPORT: 'Passport',
  DRIVING_LICENCE: 'Driving licence',
};

/** Tells a clerk what to look at. */
export const FINDING_LABELS: Record<IdentityFinding, string> = {
  NAME_DIFFERS: 'The name differs from the one in the account.',
  UNDER_AGE: 'The applicant is under 18.',
  REJECTED_BEFORE: 'An earlier attempt was rejected.',
  WEAK_DOCUMENT: 'A driving licence proves less than an identity card or passport.',
  DOCUMENT_IN_USE: 'Another applicant has registered with the same document.',
  SAME_PERSON: 'Another applicant has the same name and date of birth.',
};
