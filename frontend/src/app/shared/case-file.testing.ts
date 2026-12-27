import { HttpTestingController } from '@angular/common/http/testing';
import {
  Appeal,
  Application,
  ApplicationData,
  CaseDetails,
  DepartmentalReview,
  DocumentFolder,
  SiteVisit,
} from '../api/models';

/** An application for tests. */
export const APPLICATION: Application = {
  id: 'a1',
  reference: 'PT-2026-000001',
  permitType: 'EXTENSION',
  siteAddress: '12 Mill Lane',
  status: 'AWAITING_DECISION',
  createdAt: '2026-06-01T10:00:00Z',
};
/** What its applicant wants to build. */
export const PROJECT: ApplicationData = {
  permitType: 'EXTENSION',
  siteAddress: '12 Mill Lane',
  region: 'NORTH',
  description: 'A second floor.',
  estimatedCost: 300000,
  heritageZone: true,
  floodZone: false,
};
/** The same application, as staff see it. */
export const CASE: CaseDetails = {
  application: APPLICATION,
  applicantName: 'Alice Applicant',
  data: PROJECT,
  riskLevel: 'HIGH',
  fee: 800,
  notes: [],
  timeline: [
    { type: 'APPLICATION_SUBMITTED', occurredAt: '2026-06-01T10:00:00Z', actor: 'alice' },
    { type: 'AWAITING_PAYMENT', occurredAt: '2026-06-01T10:00:01Z', actor: 'system' },
  ],
};
const FOLDER: DocumentFolder = {
  slots: [
    {
      type: 'SITE_PLAN',
      uploadable: false,
      needed: false,
      document: { filename: 'plan.pdf', size: 2048, uploadedAt: '2026-06-01T10:00:00Z' },
    },
    { type: 'PHOTOS', uploadable: false, needed: true },
  ],
};

/** Answers the requests behind a case file. */
export function answerCaseFile(
  http: HttpTestingController,
  answers: {
    details?: Partial<CaseDetails>;
    reviews?: DepartmentalReview[];
    visits?: SiteVisit[];
    appeals?: Appeal[];
  } = {},
) {
  http.expectOne('/api/cases/a1').flush({ ...CASE, ...answers.details });
  http.expectOne('/api/applications/a1/documents').flush(FOLDER);
  http.expectOne('/api/cases/a1/reviews').flush(answers.reviews ?? []);
  http.expectOne('/api/applications/a1/visits').flush(answers.visits ?? []);
  http.expectOne('/api/applications/a1/appeals').flush(answers.appeals ?? []);
}
