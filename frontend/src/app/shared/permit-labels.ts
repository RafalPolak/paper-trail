import {
  ApplicationStatus,
  AppealVote,
  Department,
  PermitDocumentType,
  PermitType,
  Region,
  RiskLevel,
} from '../api/models';
import { Tone } from './tone';

/** What people call the kinds of projects. */
export const PERMIT_LABELS: Record<PermitType, string> = {
  NEW_BUILDING: 'New building',
  EXTENSION: 'Extension',
  RENOVATION: 'Renovation',
  DEMOLITION: 'Demolition',
};

/** What people call the parts of town. */
export const REGION_LABELS: Record<Region, string> = {
  NORTH: 'North of the river',
  SOUTH: 'South of the river',
};

/** What people call the departments. */
export const DEPARTMENT_LABELS: Record<Department, string> = {
  FIRE: 'Fire safety',
  ENVIRONMENT: 'Environment',
  HERITAGE: 'Heritage',
};

/** What people call the levels of risk. */
export const RISK_LABELS: Record<RiskLevel, string> = {
  LOW: 'Low',
  MEDIUM: 'Medium',
  HIGH: 'High',
};

/** What a vote on an appeal means for the project. */
export const VOTE_LABELS: Record<AppealVote, string> = {
  UPHOLD: 'Approve the project after all',
  DISMISS: 'Keep the rejection',
  REMAND: 'Let a case officer decide again',
};

/** What people call the documents of an application. */
export const PERMIT_DOCUMENT_LABELS: Record<PermitDocumentType, string> = {
  SITE_PLAN: 'Site plan',
  FLOOR_PLAN: 'Floor plan',
  OWNERSHIP_PROOF: 'Proof of ownership',
  PHOTOS: 'Photos of the site',
  HERITAGE_STATEMENT: 'Heritage statement',
};

/** Where an application stands, in words for applicants and staff alike. */
export const STATUS_LABELS: Record<ApplicationStatus, { label: string; tone: Tone }> = {
  DRAFT: { label: 'Draft', tone: 'neutral' },
  SUBMITTED: { label: 'Submitted', tone: 'neutral' },
  AWAITING_PAYMENT: { label: 'Waiting for the fee', tone: 'attention' },
  CANCELLED_UNPAID: { label: 'Closed', tone: 'neutral' },
  IN_DOCUMENT_CHECK: { label: 'Checking documents', tone: 'neutral' },
  AWAITING_DOCUMENTS: { label: 'Waiting for you', tone: 'attention' },
  IN_REVIEW: { label: 'In review', tone: 'neutral' },
  AWAITING_INSPECTION: { label: 'Inspection', tone: 'neutral' },
  AWAITING_REMEDIATION: { label: 'Waiting for you', tone: 'attention' },
  AWAITING_DECISION: { label: 'Ready to decide', tone: 'good' },
  APPROVED: { label: 'Approved', tone: 'good' },
  REJECTED: { label: 'Rejected', tone: 'bad' },
  IN_APPEAL: { label: 'In appeal', tone: 'neutral' },
  REJECTED_FINAL: { label: 'Rejected', tone: 'bad' },
  WITHDRAWN: { label: 'Withdrawn', tone: 'neutral' },
  REJECTED_INCOMPLETE: { label: 'Rejected', tone: 'bad' },
};
